// Artillery Optics: hobby Minecraft 1.20.1 (Fabric) mod, addon for Create Big Cannons.
// Cannons, targets, probes and firing solutions here are in-game blocks, entities and coordinates only.
package dev.CAOproject.artilleryoptics.hud;

/**
 * Sideways position of the Y slice. It starts on the centremost probe and Ctrl+scroll moves it in whole blocks; the offset
 * stops at its ends (no wrap) and returns to the centre whenever a new salvo's data arrives. Pure state.
 */
public final class SliceModel {
    private int lastSalvo = Integer.MIN_VALUE;
    private double centreLateral;
    private double limit = 10.0;
    private int offset;

    /**
     * Feeds the current data: the salvo id (so a new salvo recentres), the centremost probe's lateral position, and how far
     * the data reaches either side of it (the slice stops there).
     */
    public void sync(int salvoId, double centremostLateral, double reach) {
        centreLateral = centremostLateral;
        limit = Math.max(0.0, reach);
        if (salvoId != lastSalvo) {
            lastSalvo = salvoId;
            offset = 0;
        }
        offset = clamp(offset);
    }

    /** Moves by {@code notches} blocks (positive = right). Returns whether the slice actually moved. */
    public boolean scroll(int notches) {
        int before = offset;
        offset = clamp(offset + notches);
        return offset != before;
    }

    /** Lateral position of the slice, blocks right of the bore line. */
    public double lateral() { return centreLateral + offset; }

    public int offset() { return offset; }

    public void reset() {
        offset = 0;
        lastSalvo = Integer.MIN_VALUE;
    }

    private int clamp(int value) {
        int max = (int) Math.floor(limit);
        return Math.max(-max, Math.min(max, value));
    }
}
