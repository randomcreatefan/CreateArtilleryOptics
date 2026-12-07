// Artillery Optics: hobby Minecraft 1.20.1 (Fabric) mod, addon for Create Big Cannons.
// Cannons, targets, probes and firing solutions here are in-game blocks, entities and coordinates only.
package dev.CAOproject.artilleryoptics.coordinator;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import dev.CAOproject.artilleryoptics.identity.CannonIdentity;

/**
 * Pure rules of the Coordinator registry (M6), with no Minecraft classes.
 * <ul>
 * <li>Registration: a cannon identity can be registered once per Coordinator, and a mount appears at most once (a newer
 * generation replaces an older one, an older generation than the listed one is refused); an invalid identity is refused; INVALID
 * is sticky until the cannon is re-added.</li>
 * <li>Access: the owner and the authorization list may use the Coordinator (map, registration edits); only the owner grants or
 * revokes; operators have admin authority over everything. Always checked on the server.</li>
 * <li>Copies: the item carries an id and a sequence token. Presenting the current token makes that stack authoritative and
 * rotates the token; a stack with a stale token is a copy and is reissued as a new, empty Coordinator. The server cannot tell
 * an NBT copy from the original, so whichever is used first wins; that is inherent, not a bug.</li>
 * </ul>
 */
public final class CoordinatorRegistry {
    public enum AddResult { ADDED, REPLACED_OLDER, DUPLICATE, STALE_GENERATION, INVALID_IDENTITY, UNKNOWN_COORDINATOR }

    public enum BindResult { BOUND, REBOUND, ALREADY_BOUND, UNKNOWN_COORDINATOR }

    public enum ClaimKind { AUTHORITATIVE, STALE_COPY, UNKNOWN }

    public record Claim(ClaimKind kind, long nextToken) {}

    private final Map<String, Coordinator> coordinators = new LinkedHashMap<>();
    private long nextId = 1;

    public Coordinator create(UUID owner) {
        String id;
        do { id = "C" + (nextId++); } while (coordinators.containsKey(id));
        Coordinator coordinator = new Coordinator(id, owner, 1);
        coordinators.put(id, coordinator);
        return coordinator;
    }

    /** Restores a saved coordinator (persistence). Advances the id counter past it. */
    public Coordinator restore(String id, UUID owner, long token) {
        Coordinator coordinator = new Coordinator(id, owner, token);
        coordinators.put(id, coordinator);
        if (id.startsWith("C")) {
            try { nextId = Math.max(nextId, Long.parseLong(id.substring(1)) + 1); } catch (NumberFormatException ignored) { }
        }
        return coordinator;
    }

    public Coordinator get(String id) { return coordinators.get(id); }

    public List<Coordinator> all() { return new ArrayList<>(coordinators.values()); }

    // ----------------------------------------------------------- registration

    public AddResult add(String coordinatorId, CannonIdentity cannon, boolean identityValid, long tick) {
        Coordinator coordinator = coordinators.get(coordinatorId);
        if (coordinator == null) return AddResult.UNKNOWN_COORDINATOR;
        if (!identityValid) return AddResult.INVALID_IDENTITY;
        boolean replaced = false;
        for (int i = 0; i < coordinator.registrations().size(); i++) {
            Registration existing = coordinator.registrations().get(i);
            if (existing.cannon().equals(cannon)) return AddResult.DUPLICATE;
            boolean samePosition = existing.cannon().dimension().equals(cannon.dimension())
                && existing.cannon().x() == cannon.x() && existing.cannon().y() == cannon.y() && existing.cannon().z() == cannon.z();
            if (!samePosition) continue;
            // A mount holds one cannon at a time, so only one generation of it may be listed: the Coordinator never lists two
            // entries that could be ordered to fire from the same mount. An older generation is necessarily gone and is replaced.
            if (existing.cannon().generation() > cannon.generation()) return AddResult.STALE_GENERATION;
            coordinator.registrations().remove(i);
            replaced = true;
            i--;
        }
        coordinator.registrations().add(new Registration(cannon, tick, CannonState.REGISTERED, tick));
        return replaced ? AddResult.REPLACED_OLDER : AddResult.ADDED;
    }

    /** Removes the registration at {@code index}; returns whether there was one. */
    public boolean remove(String coordinatorId, int index) {
        Coordinator coordinator = coordinators.get(coordinatorId);
        if (coordinator == null || index < 0 || index >= coordinator.registrations().size()) return false;
        coordinator.registrations().remove(index);
        return true;
    }

    /** Records the state last verified for a registration. */
    public void record(String coordinatorId, int index, CannonState state, long tick) {
        Coordinator coordinator = coordinators.get(coordinatorId);
        if (coordinator == null || index < 0 || index >= coordinator.registrations().size()) return;
        Registration existing = coordinator.registrations().get(index);
        // INVALID is sticky: nothing but re-adding clears it.
        if (existing.lastKnown() == CannonState.INVALID && state != CannonState.INVALID) return;
        coordinator.registrations().set(index, existing.withState(state, tick));
    }

    // ---------------------------------------------------------------- spotters

    /** Binds a Spotter to one Coordinator; a Spotter has exactly one binding, so it leaves any other Coordinator it was bound to. */
    public BindResult bindSpotter(String coordinatorId, String spotterId) {
        Coordinator target = coordinators.get(coordinatorId);
        if (target == null) return BindResult.UNKNOWN_COORDINATOR;
        if (target.spotters().contains(spotterId)) return BindResult.ALREADY_BOUND;
        boolean moved = false;
        for (Coordinator other : coordinators.values()) moved |= other.spotters().remove(spotterId);
        target.spotters().add(spotterId);
        return moved ? BindResult.REBOUND : BindResult.BOUND;
    }

    /** The Coordinator a Spotter is bound to, or null. */
    public String spotterBinding(String spotterId) {
        for (Coordinator coordinator : coordinators.values()) if (coordinator.spotters().contains(spotterId)) return coordinator.id();
        return null;
    }

    public boolean unbindSpotter(String spotterId) {
        boolean removed = false;
        for (Coordinator coordinator : coordinators.values()) removed |= coordinator.spotters().remove(spotterId);
        return removed;
    }

    // ---------------------------------------------------------------- access

    /** May this player use the Coordinator (map access, registration edits)? */
    public boolean canUse(String coordinatorId, UUID player, boolean operator) {
        Coordinator coordinator = coordinators.get(coordinatorId);
        return coordinator != null && (operator || coordinator.authorizes(player));
    }

    /** May this player grant or revoke authorization? Owner or operator only. */
    public boolean canManage(String coordinatorId, UUID player, boolean operator) {
        Coordinator coordinator = coordinators.get(coordinatorId);
        return coordinator != null && (operator || coordinator.owner().equals(player));
    }

    /** Grants authorization. False when the actor may not, the coordinator is unknown, or the target already has access. */
    public boolean grant(String coordinatorId, UUID actor, boolean actorOperator, UUID target) {
        if (!canManage(coordinatorId, actor, actorOperator)) return false;
        Coordinator coordinator = coordinators.get(coordinatorId);
        if (coordinator.owner().equals(target)) return false;
        return coordinator.authorized().add(target);
    }

    public boolean revoke(String coordinatorId, UUID actor, boolean actorOperator, UUID target) {
        if (!canManage(coordinatorId, actor, actorOperator)) return false;
        return coordinators.get(coordinatorId).authorized().remove(target);
    }

    // ----------------------------------------------------------------- copies

    /** A stack with this id and token is used. The current token is authoritative and rotates; any other is a stale copy. */
    public Claim claim(String id, long itemToken) {
        Coordinator coordinator = coordinators.get(id);
        if (coordinator == null) return new Claim(ClaimKind.UNKNOWN, 0);
        if (coordinator.token() != itemToken) return new Claim(ClaimKind.STALE_COPY, 0);
        coordinator.setToken(coordinator.token() + 1);
        return new Claim(ClaimKind.AUTHORITATIVE, coordinator.token());
    }
}
