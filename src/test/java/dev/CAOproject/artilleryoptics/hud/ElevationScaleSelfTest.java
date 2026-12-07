// Artillery Optics: hobby Minecraft 1.20.1 (Fabric) mod, addon for Create Big Cannons.
// Cannons, targets, probes and firing solutions here are in-game blocks, entities and coordinates only.
package dev.CAOproject.artilleryoptics.hud;

public final class ElevationScaleSelfTest {
    private ElevationScaleSelfTest() {}

    public static void main(String[] args) {
        // Below the limit.
        check(ElevationScale.display(25.2) == 25.2 && ElevationScale.pointer(25.2) == 25.2, "below 60: shown as is");
        check(!ElevationScale.beyondLimit(25.2), "below 60 is within the limit");
        // Exactly at the limit.
        check(ElevationScale.display(60.0) == 60.0 && ElevationScale.pointer(60.0) == 60.0, "exactly 60 is allowed");
        check(!ElevationScale.beyondLimit(60.0), "60 is not beyond the limit");
        // Above the limit: neither value nor pointer may exceed 60.
        for (double raw : new double[] {60.0001, 61.0, 75.5, 90.0, 179.0, 1.0e9}) {
            check(ElevationScale.display(raw) <= 60.0, "displayed value above 60 for " + raw);
            check(ElevationScale.pointer(raw) <= 60.0, "pointer above 60 for " + raw);
            check(ElevationScale.display(raw) == 60.0 && ElevationScale.pointer(raw) == 60.0, "clamped to exactly 60 for " + raw);
            check(ElevationScale.beyondLimit(raw), "flagged beyond the limit for " + raw);
        }
        // Depression: number kept, pointer rests at zero.
        check(ElevationScale.display(-12.5) == -12.5, "depression is printed");
        check(ElevationScale.pointer(-12.5) == 0.0, "pointer never drawn below the dial start");
        check(ElevationScale.pointer(0.0) == 0.0, "zero");
        System.out.println("Elevation scale: all self-tests passed.");
    }

    private static void check(boolean condition, String message) {
        if (!condition) throw new AssertionError("FAILED: " + message);
    }
}
