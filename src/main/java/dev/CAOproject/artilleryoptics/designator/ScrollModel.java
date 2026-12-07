// Artillery Optics: hobby Minecraft 1.20.1 (Fabric) mod, addon for Create Big Cannons.
// Cannons, targets, probes and firing solutions here are in-game blocks, entities and coordinates only.
package dev.CAOproject.artilleryoptics.designator;

/**
 * Vertical scroll arithmetic for a list that may be taller than the space it is shown in. Pure, so the clamping and
 * visibility rules are unit-tested; the screen only feeds it sizes and mouse-wheel steps.
 */
public final class ScrollModel {
    private int contentHeight;
    private int viewHeight;
    private int offset;

    public void setSizes(int contentHeight, int viewHeight) {
        this.contentHeight = Math.max(0, contentHeight);
        this.viewHeight = Math.max(0, viewHeight);
        offset = clamp(offset);
    }

    public int maxOffset() { return Math.max(0, contentHeight - viewHeight); }

    public int offset() { return offset; }

    public boolean scrollable() { return maxOffset() > 0; }

    /** Moves by {@code pixels} (positive = further down the list) and returns whether the offset changed. */
    public boolean scrollBy(int pixels) {
        int before = offset;
        offset = clamp(offset + pixels);
        return offset != before;
    }

    /** True when any part of a row at {@code rowTop} with the given height is inside the view. */
    public boolean isVisible(int rowTop, int rowHeight) {
        int top = rowTop - offset;
        return top + rowHeight > 0 && top < viewHeight;
    }

    /** Screen offset of a row relative to the top of the view. */
    public int rowY(int rowTop) { return rowTop - offset; }

    private int clamp(int value) { return Math.max(0, Math.min(value, maxOffset())); }
}
