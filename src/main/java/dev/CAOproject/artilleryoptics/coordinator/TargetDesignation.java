// Artillery Optics: hobby Minecraft 1.20.1 (Fabric) mod, addon for Create Big Cannons.
// Cannons, targets, probes and firing solutions here are in-game blocks, entities and coordinates only.
package dev.CAOproject.artilleryoptics.coordinator;

import java.util.Locale;

import dev.CAOproject.artilleryoptics.solution.TerrainHeights;

/**
 * Designating a target on a Coordinator, by map click or by typed coordinates. Only X and Z are the player's input: Y is always the
 * surface level of that block (its top face), taken from the Coordinator's probed or registered terrain, never from unobserved terrain.
 * A column nobody has observed has no surface level, so it cannot be designated (UNKNOWN_SURFACE) unless the player gives a Y, which is
 * then kept as a manual height and labelled MANUAL. Typed coordinates are "x z" or "x y z", separated by spaces or commas; with three
 * numbers the middle one is only used as the manual height for an unobserved column and is ignored when a surface is known. Pure.
 */
public final class TargetDesignation {
    public enum Status { OK, BAD_INPUT, UNKNOWN_SURFACE }

    public enum HeightSource { PROBED_SURFACE, MANUAL }

    public record Parsed(boolean valid, String problem, int x, int z, double manualY) {
        public boolean hasManualY() { return !Double.isNaN(manualY); }
    }

    public record Designated(Status status, String message, int x, int z, double y, HeightSource source) {
        public boolean ok() { return status == Status.OK; }
    }

    private static final double LIMIT = 30_000_000.0;

    private TargetDesignation() {}

    public static Parsed parse(String text) {
        if (text == null || text.isBlank()) return bad("no coordinates given");
        String[] parts = text.trim().replace(',', ' ').split("\\s+");
        if (parts.length != 2 && parts.length != 3) return bad("give X Z, or X Y Z");
        double[] v = new double[parts.length];
        for (int i = 0; i < parts.length; i++) {
            try {
                v[i] = Double.parseDouble(parts[i]);
            } catch (NumberFormatException e) {
                return bad("not a number: " + parts[i]);
            }
            if (!Double.isFinite(v[i]) || Math.abs(v[i]) > LIMIT) return bad("coordinate out of range: " + parts[i]);
        }
        double x = v[0];
        double z = v[parts.length - 1];
        double y = parts.length == 3 ? v[1] : Double.NaN;
        return new Parsed(true, null, (int) Math.floor(x), (int) Math.floor(z), y);
    }

    private static Parsed bad(String problem) { return new Parsed(false, problem, 0, 0, Double.NaN); }

    /** Resolves a column to a target: the probed surface when there is one, else the manual height, else UNKNOWN_SURFACE. */
    public static Designated designate(int x, int z, double manualY, TerrainHeights known) {
        double top = known.topFace(x, z);
        if (!Double.isNaN(top)) {
            return new Designated(Status.OK, String.format(Locale.ROOT, "%d %d surface %.0f (probed)", x, z, top), x, z, top, HeightSource.PROBED_SURFACE);
        }
        if (!Double.isNaN(manualY)) {
            return new Designated(Status.OK, String.format(Locale.ROOT, "%d %d height %.0f (MANUAL, surface not observed)", x, z, manualY), x, z, manualY, HeightSource.MANUAL);
        }
        return new Designated(Status.UNKNOWN_SURFACE, String.format(Locale.ROOT, "%d %d: surface not observed; probe or scout it, or give Y", x, z), x, z, Double.NaN, null);
    }

    /** Typed coordinates in one step. */
    public static Designated fromText(String text, TerrainHeights known) {
        Parsed p = parse(text);
        if (!p.valid()) return new Designated(Status.BAD_INPUT, p.problem(), 0, 0, Double.NaN, null);
        return designate(p.x(), p.z(), p.manualY(), known);
    }

    /** A map click at world coordinates (the cell under the cursor). */
    public static Designated fromMapClick(double worldX, double worldZ, TerrainHeights known) {
        if (!Double.isFinite(worldX) || !Double.isFinite(worldZ)) return new Designated(Status.BAD_INPUT, "bad click position", 0, 0, Double.NaN, null);
        return designate((int) Math.floor(worldX), (int) Math.floor(worldZ), Double.NaN, known);
    }
}
