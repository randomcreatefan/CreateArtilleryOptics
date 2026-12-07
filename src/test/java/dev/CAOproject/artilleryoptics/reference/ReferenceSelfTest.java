// Artillery Optics: hobby Minecraft 1.20.1 (Fabric) mod, addon for Create Big Cannons.
// Cannons, targets, probes and firing solutions here are in-game blocks, entities and coordinates only.
package dev.CAOproject.artilleryoptics.reference;

public final class ReferenceSelfTest {
    private ReferenceSelfTest() {}

    public static void main(String[] args) {
        ReferenceLoad a = ReferenceLoad.of(ReferenceLoad.BIG_CARTRIDGE_CHARGES, 12, 0, 2.0, 0.0);
        check(ReferenceLoad.BIG_CARTRIDGE_CHARGES == 4, "the standard is a big cartridge: 4 charges");
        check(a.charges() == 4 && Math.abs(a.launchSpeed() - 8.0) < 1e-9, "4 charges x 2 = 8 b/t");
        // Independence from the barrel and from CBC's safe count: only the charges and the power matter.
        check(ReferenceLoad.of(4, 5, 9, 2.0, 0.0).launchSpeed() == a.launchSpeed(), "barrel length does not change it");
        check(ReferenceLoad.of(4, 30, 1, 2.0, 0.0).launchSpeed() == a.launchSpeed(), "safe-charge count does not change it");
        ReferenceLoad d = ReferenceLoad.of(4, 12, 4, 2.0, 7.5);
        check(d.overridden() && d.launchSpeed() == 7.5 && d.charges() == 0, "an override replaces the computation");
        check(!ReferenceLoad.of(0, 12, 4, 2.0, 0.0).usable(), "zero charges: not usable");
        check(!ReferenceLoad.of(4, 12, 4, 0.0, 0.0).usable(), "zero power per charge: not usable");
        check(ReferenceLoad.of(4, 12, 4, 2.0, 0.0).equals(ReferenceLoad.of(4, 12, 4, 2.0, 0.0)), "deterministic");
        System.out.println("Reference load: all self-tests passed.");
    }

    private static void check(boolean condition, String message) {
        if (!condition) throw new AssertionError("FAILED: " + message);
    }
}
