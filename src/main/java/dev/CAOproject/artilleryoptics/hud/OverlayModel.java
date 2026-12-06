package dev.CAOproject.artilleryoptics.hud;

/**
 * Open/closed state of the Designator's sight overlay, kept free of Minecraft so the rules are unit-tested.
 * <ul>
 * <li>it opens only while the Designator is held;</li>
 * <li>it closes on Escape (which it consumes, so the pause menu does not open), on the X button, on death, and as soon
 * as the Designator is no longer held;</li>
 * <li>damage does not close it (intentional, per the interface decisions).</li>
 * </ul>
 */
public final class OverlayModel {
    private boolean open;
    private boolean cursorFree;

    public boolean isOpen() { return open; }

    /** True while the player has freed the mouse cursor (mouse-look is the default). Always false while closed. */
    public boolean cursorFree() { return open && cursorFree; }

    /** Frees or re-grabs the cursor. Returns the new state; does nothing while the overlay is closed. */
    public boolean toggleCursor() {
        if (!open) return false;
        cursorFree = !cursorFree;
        return cursorFree;
    }

    /** Opens the overlay. Refused (returns false) when no Designator is held. */
    public boolean open(boolean holdingDesignator) {
        if (!holdingDesignator) return false;
        open = true;
        cursorFree = false;
        return true;
    }

    public void close() {
        open = false;
        cursorFree = false;
    }

    /** Escape pressed. Returns true when the overlay was open, so the key press must be consumed. */
    public boolean onEscape() {
        if (!open) return false;
        close();
        return true;
    }

    /** Per-tick check. Returns true when this call closed the overlay. */
    public boolean tick(boolean holdingDesignator, boolean playerAlive) {
        if (open && (!holdingDesignator || !playerAlive)) {
            close();
            return true;
        }
        return false;
    }
}
