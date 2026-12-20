// Artillery Optics: hobby Minecraft 1.20.1 (Fabric) mod, addon for Create Big Cannons.
// Cannons, targets, probes and firing solutions here are in-game blocks, entities and coordinates only.
package dev.CAOproject.artilleryoptics.coordinator;

public final class PendingAcceptsSelfTest {
    private PendingAcceptsSelfTest() {}

    public static void main(String[] args) {
        PendingAccepts.clear();
        testOfferThenAccept();
        testOneShotPerOrder();
        testExpiry();
        testIndependentKeys();
        testPrune();
        System.out.println("Pending accepts: all self-tests passed.");
    }

    /** The core flow: the first command is refused (offer recorded), the repeat within the expiry is accepted. */
    private static void testOfferThenAccept() {
        check(!PendingAccepts.accept("cannon1 -> 120.0 64.0 300.0 false", 1000), "the first command through cover is not accepted");
        check(PendingAccepts.accept("cannon1 -> 120.0 64.0 300.0 false", 1000 + PendingAccepts.TTL_TICKS - 1),
            "the same command again, just inside the expiry, is accepted");
    }

    /** One acceptance is consumed by one order: a third identical command needs its own offer and repeat. */
    private static void testOneShotPerOrder() {
        String key = "cannon2 -> 10.0 64.0 20.0 true";
        check(!PendingAccepts.accept(key, 2000), "offered");
        check(PendingAccepts.accept(key, 2100), "accepted once");
        check(!PendingAccepts.accept(key, 2100), "the acceptance was consumed: the next command is refused again");
    }

    /** An offer past its expiry is not accepted; it silently becomes a fresh offer. */
    private static void testExpiry() {
        String key = "cannon3 -> 5.0 64.0 5.0 false";
        check(!PendingAccepts.accept(key, 3000), "offered");
        check(!PendingAccepts.accept(key, 3000 + PendingAccepts.TTL_TICKS + 1), "too late: the offer expired, the command is refused");
        check(PendingAccepts.accept(key, 3000 + PendingAccepts.TTL_TICKS + 1 + PendingAccepts.TTL_TICKS - 1),
            "and the refusal counted as a fresh offer that can be accepted");
    }

    /** Offers are per key: accepting one designation says nothing about another's offer. */
    private static void testIndependentKeys() {
        check(!PendingAccepts.accept("k1", 4000), "k1 offered");
        check(!PendingAccepts.accept("k2", 4000), "k2 offered separately");
        check(PendingAccepts.accept("k1", 4001), "k1 alone was accepted");
        check(PendingAccepts.accept("k2", 4001), "k2's own offer is untouched by k1's acceptance");
        check(!PendingAccepts.accept("k2", 4002), "and k2's acceptance was also consumed by one order");
    }

    /** Expired offers are forgotten, so the table only holds live ones. */
    private static void testPrune() {
        PendingAccepts.clear();
        PendingAccepts.accept("old", 5000);  // expires at 5600
        PendingAccepts.accept("live", 5500); // expires at 6100
        PendingAccepts.accept("old", 5601);  // the prune inside this call drops "old", "live" survives, "old" is re-offered
        PendingAccepts.accept("live", 5602); // consuming "live" removes it
        check(PendingAccepts.size() == 1, "only the re-offered designation is still held");
    }

    private static void check(boolean condition, String label) {
        if (!condition) throw new AssertionError("FAILED: " + label);
    }
}
