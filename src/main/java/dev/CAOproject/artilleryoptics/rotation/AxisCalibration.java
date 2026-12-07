// Artillery Optics: hobby Minecraft 1.20.1 (Fabric) mod, addon for Create Big Cannons.
// Cannons, targets, probes and firing solutions here are in-game blocks, entities and coordinates only.
package dev.CAOproject.artilleryoptics.rotation;

/**
 * Learns, for one axis of one mount, whether adding to CBC's angle raises or lowers the measured value (bearing or elevation of the
 * bore), so the controller works without assuming CBC's sign conventions. Until learned it uses +1 with small steps and waits for the
 * measured value to move before commanding again. Pure.
 */
public final class AxisCalibration {
    private int sign;
    private boolean pending;
    private double before;
    private double commanded;

    /** +1 or -1; +1 until learned. */
    public int sign() { return sign == 0 ? 1 : sign; }

    public boolean calibrated() { return sign != 0; }

    /** True while a calibration step has been commanded and its effect has not been seen yet: do not command this axis again. */
    public boolean waiting() { return pending; }

    /** Records a command: the measured value just before and the CBC angle change applied (in CBC's own sign). */
    public void commanded(double measuredBefore, double cbcDelta) {
        before = measuredBefore;
        commanded = cbcDelta;
        pending = sign == 0 && Math.abs(cbcDelta) > 1.0e-9;
    }

    /** Feed the freshly measured value each tick. {@code wrap} for bearings. */
    public void observe(double measuredNow, boolean wrap) {
        if (!pending) return;
        double change = wrap ? AimController.angleDiff(measuredNow, before) : measuredNow - before;
        if (Math.abs(change) < 0.005) return; // nothing has moved yet
        sign = (change > 0) == (commanded > 0) ? 1 : -1;
        pending = false;
    }
}
