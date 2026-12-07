// Artillery Optics: hobby Minecraft 1.20.1 (Fabric) mod, addon for Create Big Cannons.
// Cannons, targets, probes and firing solutions here are in-game blocks, entities and coordinates only.
package dev.CAOproject.artilleryoptics.coordinator;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/**
 * One Coordinator as the world registry holds it: the registry, not the item, is authoritative. The item only carries the
 * id and a sequence token. No cap on registrations.
 */
public final class Coordinator {
    private final String id;
    private final UUID owner;
    private final Set<UUID> authorized = new LinkedHashSet<>();
    private final List<Registration> registrations = new ArrayList<>();
    private final Set<String> spotters = new LinkedHashSet<>();
    private long token;

    public Coordinator(String id, UUID owner, long token) {
        this.id = id;
        this.owner = owner;
        this.token = token;
    }

    public String id() { return id; }
    public UUID owner() { return owner; }
    public long token() { return token; }
    void setToken(long token) { this.token = token; }
    public Set<UUID> authorized() { return authorized; }
    public List<Registration> registrations() { return registrations; }
    /** Ids of the Spotters bound to this Coordinator (the recon tool list). */
    public Set<String> spotters() { return spotters; }

    /** Owner, or a player on the authorization list. Operators are handled by the caller. */
    public boolean authorizes(UUID player) {
        return owner.equals(player) || authorized.contains(player);
    }
}
