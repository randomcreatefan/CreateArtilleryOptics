// Artillery Optics: hobby Minecraft 1.20.1 (Fabric) mod, addon for Create Big Cannons.
// Cannons, targets, probes and firing solutions here are in-game blocks, entities and coordinates only.
package dev.CAOproject.artilleryoptics.identity;

import java.util.List;

public final class IdentitySelfTest {
    private IdentitySelfTest() {}

    public static void main(String[] args) {
        testGenerations();
        testIndependentPositions();
        testFormat();
        testPersistenceRoundTrip();
        testCurrentAndLinkState();
        testDebounce();
        System.out.println("Cannon identity: all self-tests passed.");
    }

    private static void testGenerations() {
        CannonIdentityRegistry registry = new CannonIdentityRegistry();
        CannonIdentity first = registry.observeAssembled("minecraft:overworld", -2, 173, 1);
        check(first.generation() == 1 && registry.isValid(first), "first assembly is generation 1 and valid");
        check(registry.observeAssembled("minecraft:overworld", -2, 173, 1).equals(first),
            "observing again (rotation, reload) keeps the identity");
        CannonIdentity gone = registry.observeDisassembled("minecraft:overworld", -2, 173, 1);
        check(first.equals(gone), "disassembly reports the identity that was invalidated");
        check(!registry.isValid(first), "disassembly invalidates the identity");
        check(registry.observeDisassembled("minecraft:overworld", -2, 173, 1) == null, "disassembling twice does nothing");
        CannonIdentity second = registry.observeAssembled("minecraft:overworld", -2, 173, 1);
        check(second.generation() == 2 && registry.isValid(second), "reassembly gets the next generation");
        check(!registry.isValid(first), "the old generation never becomes valid again");
        registry.observeDisassembled("minecraft:overworld", -2, 173, 1);
        check(registry.observeAssembled("minecraft:overworld", -2, 173, 1).generation() == 3, "generations keep counting");
    }

    private static void testIndependentPositions() {
        CannonIdentityRegistry registry = new CannonIdentityRegistry();
        CannonIdentity a = registry.observeAssembled("minecraft:overworld", 0, 64, 0);
        CannonIdentity b = registry.observeAssembled("minecraft:overworld", 1, 64, 0);
        CannonIdentity nether = registry.observeAssembled("minecraft:the_nether", 0, 64, 0);
        registry.observeDisassembled("minecraft:overworld", 0, 64, 0);
        check(!registry.isValid(a) && registry.isValid(b) && registry.isValid(nether), "other cannons are unaffected");
        check(!registry.isValid(new CannonIdentity("minecraft:overworld", 9, 9, 9, 1)), "an unknown position is not valid");
        check(!registry.isValid(new CannonIdentity("minecraft:overworld", 1, 64, 0, 2)), "a generation that never existed is not valid");
    }

    private static void testFormat() {
        check(new CannonIdentity("minecraft:overworld", -120, 64, 30, 3).format().equals("OVERWORLD-M120-64-30-G3"),
            "negative coordinates use the M prefix");
        check(new CannonIdentity("minecraft:the_nether", 0, -5, 7, 1).format().equals("THE_NETHER-0-M5-7-G1"), "nether, zero and negative y");
        check(new CannonIdentity("create:test/dim", 1, 2, 3, 12).format().equals("CREATE_TEST_DIM-1-2-3-G12"), "foreign dimension");
    }

    private static void testPersistenceRoundTrip() {
        CannonIdentityRegistry registry = new CannonIdentityRegistry();
        registry.observeAssembled("minecraft:overworld", 5, 70, 5);
        registry.observeDisassembled("minecraft:overworld", 5, 70, 5);
        registry.observeAssembled("minecraft:overworld", 5, 70, 5);
        registry.observeAssembled("minecraft:overworld", 6, 70, 5);
        registry.observeDisassembled("minecraft:overworld", 6, 70, 5);
        List<CannonIdentityRegistry.Entry> saved = registry.entries();

        CannonIdentityRegistry restored = new CannonIdentityRegistry();
        restored.restore(saved);
        check(restored.isValid(new CannonIdentity("minecraft:overworld", 5, 70, 5, 2)), "an assembled cannon survives a restart");
        check(!restored.isValid(new CannonIdentity("minecraft:overworld", 6, 70, 5, 1)), "a disassembled one stays invalid");
        check(restored.observeAssembled("minecraft:overworld", 6, 70, 5).generation() == 2, "and its next generation continues");
    }

    private static void testDebounce() {
        IdentityTracker t = new IdentityTracker(new CannonIdentityRegistry());
        String d = "minecraft:overworld";
        check(t.report(d, 1, 64, 1, false).kind() == IdentityTracker.Kind.NONE, "a miss at an unknown position changes nothing");
        check(t.registry().entries().isEmpty(), "and creates no entry");
        IdentityTracker.Change first = t.report(d, 1, 64, 1, true);
        check(first.kind() == IdentityTracker.Kind.ASSEMBLED && first.identity().generation() == 1, "assembly is accepted at once");
        check(t.report(d, 1, 64, 1, true).kind() == IdentityTracker.Kind.NONE, "seeing it again is not a change");
        for (int i = 0; i < IdentityTracker.MISSES_REQUIRED - 1; i++) {
            check(t.report(d, 1, 64, 1, false).kind() == IdentityTracker.Kind.NONE, "miss " + (i + 1) + " is tolerated");
        }
        check(t.current(d, 1, 64, 1) != null, "still assembled after the tolerated misses");
        t.report(d, 1, 64, 1, true);
        for (int i = 0; i < IdentityTracker.MISSES_REQUIRED - 1; i++) t.report(d, 1, 64, 1, false);
        check(t.current(d, 1, 64, 1) != null, "a sighting resets the miss count");
        t.report(d, 1, 64, 1, true);
        IdentityTracker.Change gone = null;
        for (int i = 0; i < IdentityTracker.MISSES_REQUIRED; i++) {
            IdentityTracker.Change c = t.report(d, 1, 64, 1, false);
            if (c.kind() != IdentityTracker.Kind.NONE) gone = c;
        }
        check(gone.kind() == IdentityTracker.Kind.DISASSEMBLED && gone.identity().generation() == 1, "enough consecutive misses invalidate generation 1");
        check(t.current(d, 1, 64, 1) == null && !t.registry().isValid(first.identity()), "the old identity is invalid");
        check(t.report(d, 1, 64, 1, false).kind() == IdentityTracker.Kind.NONE, "misses on a disassembled position do nothing");
        IdentityTracker.Change again = t.report(d, 1, 64, 1, true);
        check(again.kind() == IdentityTracker.Kind.ASSEMBLED && again.identity().generation() == 2, "reassembly is generation 2");
        check(t.assembledEntries().size() == 1, "one assembled entry to recheck");
        t.report(d, 5, 70, 5, true);
        check(t.assembledEntries().size() == 2 && t.current("minecraft:the_nether", 5, 70, 5) == null, "positions are per dimension");
        // Restored registry: pending misses are not carried over.
        CannonIdentityRegistry restored = new CannonIdentityRegistry();
        restored.restore(t.registry().entries());
        IdentityTracker t2 = new IdentityTracker(restored);
        t2.report(d, 1, 64, 1, false);
        check(t2.current(d, 1, 64, 1) != null, "a fresh tracker starts with no misses");

        // Unresolved contraption (entity not loaded far away): never a miss, never a new generation.
        IdentityTracker u = new IdentityTracker(new CannonIdentityRegistry());
        u.report(d, 5, 64, 5, true);
        for (int i = 0; i < 100_000; i++) check(u.reportUnresolved(d, 5, 64, 5, true).kind() == IdentityTracker.Kind.NONE, "running but unresolved never invalidates");
        check(u.report(d, 5, 64, 5, true).kind() == IdentityTracker.Kind.NONE && u.current(d, 5, 64, 5).generation() == 1, "back in range: still generation 1");
        u.report(d, 5, 64, 5, false); u.report(d, 5, 64, 5, false);
        u.reportUnresolved(d, 5, 64, 5, true);
        check(u.report(d, 5, 64, 5, false).kind() == IdentityTracker.Kind.NONE, "an unresolved check breaks the run of misses");
        IdentityTracker w = new IdentityTracker(new CannonIdentityRegistry());
        w.report(d, 6, 64, 6, true);
        for (int i = 0; i < IdentityTracker.UNRESOLVED_LIMIT - 1; i++) check(w.reportUnresolved(d, 6, 64, 6, false).kind() == IdentityTracker.Kind.NONE, "unknown-running is tolerated for a long time");
        check(w.reportUnresolved(d, 6, 64, 6, false).kind() == IdentityTracker.Kind.DISASSEMBLED, "unknown-running finally times out");
    }

    private static void testCurrentAndLinkState() {
        CannonIdentityRegistry registry = new CannonIdentityRegistry();
        check(registry.current("minecraft:overworld", 1, 2, 3) == null, "an unknown mount has no current identity");
        CannonIdentity first = registry.observeAssembled("minecraft:overworld", 1, 2, 3);
        check(first.equals(registry.current("minecraft:overworld", 1, 2, 3)), "current is the assembled identity");
        registry.observeDisassembled("minecraft:overworld", 1, 2, 3);
        check(registry.current("minecraft:overworld", 1, 2, 3) == null, "a disassembled mount has none");
        CannonIdentity second = registry.observeAssembled("minecraft:overworld", 1, 2, 3);
        check(second.generation() == 2 && second.equals(registry.current("minecraft:overworld", 1, 2, 3)), "reassembly is the next generation");
        check(LinkState.of(2, 2) == LinkState.CURRENT, "link made at the current generation");
        check(LinkState.of(1, 2) == LinkState.STALE, "link made before a reassembly is stale");
        check(LinkState.of(0, 2) == LinkState.UNKNOWN_LINK, "a link without a generation is unknown");
        check(LinkState.of(2, 0) == LinkState.NO_CANNON && LinkState.of(0, 0) == LinkState.NO_CANNON, "nothing assembled");
        check(LinkState.of(3, 2) == LinkState.STALE, "a generation from the future is not current either");
    }

    private static void check(boolean condition, String message) {
        if (!condition) throw new AssertionError("FAILED: " + message);
    }
}
