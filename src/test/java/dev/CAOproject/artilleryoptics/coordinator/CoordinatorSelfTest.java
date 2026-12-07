// Artillery Optics: hobby Minecraft 1.20.1 (Fabric) mod, addon for Create Big Cannons.
// Cannons, targets, probes and firing solutions here are in-game blocks, entities and coordinates only.
package dev.CAOproject.artilleryoptics.coordinator;

import java.util.UUID;

import dev.CAOproject.artilleryoptics.identity.CannonIdentity;

public final class CoordinatorSelfTest {
    private CoordinatorSelfTest() {}

    private static final UUID OWNER = new UUID(1, 1);
    private static final UUID FRIEND = new UUID(2, 2);
    private static final UUID STRANGER = new UUID(3, 3);
    private static final String OW = "minecraft:overworld";

    public static void main(String[] args) {
        testStates();
        testRegistration();
        testAccess();
        testCopies();
        testPersistenceShape();
        System.out.println("Coordinator core: all self-tests passed.");
    }

    private static void testStates() {
        check(CannonState.of(false, true, true) == CannonState.INVALID, "an invalid identity is INVALID whatever else is true");
        check(CannonState.of(false, false, false) == CannonState.INVALID, "even when unloaded");
        check(CannonState.of(true, false, true) == CannonState.UNAVAILABLE, "unloaded cannons are UNAVAILABLE");
        check(CannonState.of(true, true, true) == CannonState.OPERATIONAL, "loaded and ready");
        check(CannonState.of(true, true, false) == CannonState.REGISTERED, "loaded but not ready is only REGISTERED");
    }

    private static void testRegistration() {
        CoordinatorRegistry reg = new CoordinatorRegistry();
        Coordinator c = reg.create(OWNER);
        CannonIdentity g1 = new CannonIdentity(OW, 1, 64, 1, 1);
        check(reg.add(c.id(), g1, true, 10) == CoordinatorRegistry.AddResult.ADDED, "first registration");
        check(reg.add(c.id(), g1, true, 11) == CoordinatorRegistry.AddResult.DUPLICATE, "the same cannon twice is a duplicate");
        check(reg.add(c.id(), new CannonIdentity(OW, 2, 64, 1, 1), false, 12) == CoordinatorRegistry.AddResult.INVALID_IDENTITY, "an invalid identity is refused");
        check(reg.add("nope", g1, true, 1) == CoordinatorRegistry.AddResult.UNKNOWN_COORDINATOR, "unknown coordinator");
        check(c.registrations().size() == 1 && c.registrations().get(0).lastKnown() == CannonState.REGISTERED, "state starts as REGISTERED");

        // Sticky INVALID: the identity went invalid; nothing but re-adding clears it.
        reg.record(c.id(), 0, CannonState.INVALID, 20);
        reg.record(c.id(), 0, CannonState.OPERATIONAL, 21);
        check(c.registrations().get(0).lastKnown() == CannonState.INVALID, "INVALID is not overwritten by a later state");
        CannonIdentity g2 = new CannonIdentity(OW, 1, 64, 1, 2);
        check(reg.add(c.id(), g2, true, 30) == CoordinatorRegistry.AddResult.REPLACED_OLDER, "re-adding the reassembled cannon replaces the invalid entry");
        check(c.registrations().size() == 1 && c.registrations().get(0).cannon().equals(g2), "only the new generation remains");

        // A mount holds one cannon at a time: a newer generation replaces an older one even if that one was never marked INVALID.
        check(reg.add(c.id(), new CannonIdentity(OW, 1, 64, 1, 3), true, 40) == CoordinatorRegistry.AddResult.REPLACED_OLDER, "a newer generation replaces the listed one");
        check(c.registrations().size() == 1 && c.registrations().get(0).cannon().generation() == 3, "so the mount is listed once");
        check(reg.add(c.id(), g2, true, 41) == CoordinatorRegistry.AddResult.STALE_GENERATION, "an older generation than the listed one is refused");
        check(c.registrations().size() == 1 && c.registrations().get(0).cannon().generation() == 3, "and changes nothing");
        reg.add(c.id(), new CannonIdentity(OW, 9, 64, 9, 1), true, 42);
        check(reg.remove(c.id(), 0) && c.registrations().size() == 1, "remove by index");
        check(!reg.remove(c.id(), 5) && !reg.remove(c.id(), -1) && !reg.remove("nope", 0), "bad removals do nothing");

        Coordinator other = reg.create(FRIEND);
        check(reg.add(other.id(), g2, true, 50) == CoordinatorRegistry.AddResult.ADDED, "another Coordinator may register the same cannon (per-Coordinator uniqueness)");

        Coordinator big = reg.create(OWNER);
        for (int i = 0; i < 500; i++) reg.add(big.id(), new CannonIdentity(OW, i, 64, 0, 1), true, i);
        check(big.registrations().size() == 500, "no cap on registrations");
        check(c.id().equals("C1") && other.id().equals("C2") && big.id().equals("C3"), "ids are sequential and never reused");
    }

    private static void testAccess() {
        CoordinatorRegistry reg = new CoordinatorRegistry();
        String id = reg.create(OWNER).id();
        check(reg.canUse(id, OWNER, false) && reg.canManage(id, OWNER, false), "the owner uses and manages");
        check(!reg.canUse(id, FRIEND, false), "a stranger cannot use it");
        check(!reg.grant(id, FRIEND, false, FRIEND) && !reg.grant(id, STRANGER, false, STRANGER), "only the owner grants");
        check(reg.grant(id, OWNER, false, FRIEND), "the owner grants access");
        check(!reg.grant(id, OWNER, false, FRIEND), "granting twice changes nothing");
        check(!reg.grant(id, OWNER, false, OWNER), "the owner is not put on the list");
        check(reg.canUse(id, FRIEND, false) && !reg.canManage(id, FRIEND, false), "an authorized player uses but does not manage");
        check(!reg.revoke(id, FRIEND, false, FRIEND), "an authorized player cannot revoke");
        check(reg.revoke(id, OWNER, false, FRIEND) && !reg.canUse(id, FRIEND, false), "the owner revokes");
        check(!reg.revoke(id, OWNER, false, FRIEND), "revoking twice changes nothing");
        check(reg.canUse(id, STRANGER, true) && reg.canManage(id, STRANGER, true), "operators keep admin authority");
        check(reg.grant(id, STRANGER, true, FRIEND), "an operator can grant");
        check(!reg.canUse("nope", OWNER, true) && !reg.canManage("nope", OWNER, true), "no access to a coordinator that does not exist");
    }

    private static void testCopies() {
        CoordinatorRegistry reg = new CoordinatorRegistry();
        Coordinator c = reg.create(OWNER);
        long token = c.token();
        CoordinatorRegistry.Claim first = reg.claim(c.id(), token);
        check(first.kind() == CoordinatorRegistry.ClaimKind.AUTHORITATIVE && first.nextToken() != token, "the current token is authoritative and rotates");
        check(reg.claim(c.id(), token).kind() == CoordinatorRegistry.ClaimKind.STALE_COPY, "the old token is now a stale copy");
        CoordinatorRegistry.Claim second = reg.claim(c.id(), first.nextToken());
        check(second.kind() == CoordinatorRegistry.ClaimKind.AUTHORITATIVE, "the rotated token keeps working");
        check(reg.claim("C99", 1).kind() == CoordinatorRegistry.ClaimKind.UNKNOWN, "an id this world does not know");
        // Whoever uses a duplicated item first wins: the copy can become authoritative.
        Coordinator d = reg.create(OWNER);
        long t = d.token();
        check(reg.claim(d.id(), t).kind() == CoordinatorRegistry.ClaimKind.AUTHORITATIVE, "copy used first becomes authoritative");
        check(reg.claim(d.id(), t).kind() == CoordinatorRegistry.ClaimKind.STALE_COPY, "and the original is then stale");
    }

    private static void testPersistenceShape() {
        CoordinatorRegistry reg = new CoordinatorRegistry();
        Coordinator c = reg.restore("C7", OWNER, 5);
        check(c.token() == 5 && reg.get("C7") == c, "restore keeps id and token");
        check(reg.create(OWNER).id().equals("C8"), "new ids continue after restored ones");
        reg.restore("custom", OWNER, 1);
        check(reg.create(OWNER).id().equals("C9"), "an odd id does not break the counter");
    }

    private static void check(boolean condition, String message) {
        if (!condition) throw new AssertionError("FAILED: " + message);
    }
}
