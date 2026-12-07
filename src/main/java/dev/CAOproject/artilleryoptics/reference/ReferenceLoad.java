// Artillery Optics: hobby Minecraft 1.20.1 (Fabric) mod, addon for Create Big Cannons.
// Cannons, targets, probes and firing solutions here are in-game blocks, entities and coordinates only.
package dev.CAOproject.artilleryoptics.reference;

/**
 * The reference load probes and the solver use, independent of whatever propellant or shell is actually in the cannon. It is one
 * standard big cartridge: a fixed number of powder charges (default 4) times the power of one charge, whatever the barrel length or
 * CBC's safe-charge count (those are carried for display only). A configured speed override replaces all of it. Pure arithmetic.
 */
public record ReferenceLoad(double launchSpeed, int barrelCells, int slots, int charges, int maxSafeCharges, boolean overridden) {
    /** Charges in one big cartridge: the standard reference. */
    public static final int BIG_CARTRIDGE_CHARGES = 4;

    public static ReferenceLoad of(int charges, int barrelCells, int maxSafeCharges, double powerPerCharge, double speedOverride) {
        int fixed = Math.max(0, charges);
        if (speedOverride > 0.0) return new ReferenceLoad(speedOverride, barrelCells, barrelCells, 0, maxSafeCharges, true);
        return new ReferenceLoad(fixed * Math.max(0.0, powerPerCharge), barrelCells, barrelCells, fixed, maxSafeCharges, false);
    }

    public boolean usable() { return launchSpeed > 0.0; }
}
