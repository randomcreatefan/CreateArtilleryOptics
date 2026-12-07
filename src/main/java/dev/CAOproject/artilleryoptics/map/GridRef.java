// Artillery Optics: hobby Minecraft 1.20.1 (Fabric) mod, addon for Create Big Cannons.
// Cannons, targets, probes and firing solutions here are in-game blocks, entities and coordinates only.
package dev.CAOproject.artilleryoptics.map;

/** World-wide grid references: 100 x 100 block cells, written X<cell> Z<cell>, with M for minus (cell -1 reads M1). */
public final class GridRef {
    public static final int CELL = 100;

    private GridRef() {}

    public static int cellOf(double coordinate) { return (int) Math.floor(coordinate / CELL); }

    private static String part(int cell) { return cell < 0 ? "M" + (-cell) : Integer.toString(cell); }

    public static String ofCell(int cellX, int cellZ) { return "X" + part(cellX) + " Z" + part(cellZ); }

    public static String of(double x, double z) { return ofCell(cellOf(x), cellOf(z)); }
}
