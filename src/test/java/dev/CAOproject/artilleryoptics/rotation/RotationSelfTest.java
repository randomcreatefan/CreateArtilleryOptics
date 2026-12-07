// Artillery Optics: hobby Minecraft 1.20.1 (Fabric) mod, addon for Create Big Cannons.
// Cannons, targets, probes and firing solutions here are in-game blocks, entities and coordinates only.
package dev.CAOproject.artilleryoptics.rotation;

public final class RotationSelfTest {
    private RotationSelfTest() {}

    public static void main(String[] args) {
        testAngles();
        testStep();
        testCalibration();
        testConvergence();
        System.out.println("Rotation core: all self-tests passed.");
    }

    private static void testAngles() {
        check(near(AimController.angleDiff(10, 350), 20) && near(AimController.angleDiff(350, 10), -20), "short way round north");
        check(near(AimController.angleDiff(90, 80), 10) && near(AimController.angleDiff(80, 90), -10), "plain");
        check(near(AimController.angleDiff(180, 0), 180) && near(AimController.angleDiff(0, 180), 180), "exactly opposite is +180");
        check(near(AimController.angleDiff(720.5, 0.5), 0), "multiples of 360");
    }

    private static void testStep() {
        AimController.Step s = AimController.step(new AimController.Pose(350, 10), new AimController.Pose(10, 40), 0.5, 0.25, 1, 60);
        check(near(s.dBearing(), 0.5) && near(s.dElevation(), 0.25) && !s.arrived(), "rate limited both axes");
        AimController.Step w = AimController.step(new AimController.Pose(10, 10), new AimController.Pose(350, 10), 0.5, 0.25, 1, 60);
        check(near(w.dBearing(), -0.5), "turns the short way (west)");
        AimController.Step clamped = AimController.step(new AimController.Pose(0, 55), new AimController.Pose(0, 80), 5, 5, 1, 60);
        check(near(clamped.targetElevation(), 60) && near(clamped.dElevation(), 5), "elevation is clamped to the cannon's limit");
        AimController.Step atLimit = AimController.step(new AimController.Pose(0, 60), new AimController.Pose(0, 80), 5, 5, 1, 60);
        check(atLimit.arrived() && near(atLimit.dElevation(), 0), "at the limit it counts as arrived, never pushes past it");
        check(AimController.step(new AimController.Pose(5, 20), new AimController.Pose(5.04, 20.04), 1, 1, 1, 60).arrived(), "inside tolerance");
    }

    private static void testCalibration() {
        AxisCalibration pos = new AxisCalibration();
        check(pos.sign() == 1 && !pos.calibrated() && !pos.waiting(), "starts unknown, assumes +1");
        pos.commanded(100, 1.0);
        check(pos.waiting(), "waits for the effect");
        pos.observe(100.0, false);
        check(pos.waiting() && !pos.calibrated(), "no movement yet: keeps waiting");
        pos.observe(100.8, false);
        check(pos.calibrated() && pos.sign() == 1 && !pos.waiting(), "measured rose with the command: +1");
        AxisCalibration neg = new AxisCalibration();
        neg.commanded(100, 1.0);
        neg.observe(99.2, false);
        check(neg.calibrated() && neg.sign() == -1, "measured fell: -1");
        AxisCalibration wrap = new AxisCalibration();
        wrap.commanded(359.5, 1.0);
        wrap.observe(0.4, true);
        check(wrap.sign() == 1, "wraps through north: still +1");
        AxisCalibration both = new AxisCalibration();
        both.commanded(50, -1.0);
        both.observe(50.7, false);
        check(both.sign() == -1, "a negative command that raised the value means -1");
        pos.commanded(0, 1.0);
        check(!pos.waiting(), "once calibrated it never waits again");
    }

    /** Closed loop against a fake mount whose yaw runs backwards and whose pitch is normal. */
    private static void testConvergence() {
        double cbcYaw = 0, cbcPitch = 0;
        double yawGain = -1.0, pitchGain = 1.0; // measured = base + gain * cbc
        double bearing0 = 100, elev0 = 5;
        AxisCalibration yawCal = new AxisCalibration(), pitchCal = new AxisCalibration();
        AimController.Pose target = new AimController.Pose(130, 42);
        boolean arrived = false;
        int ticks = 0;
        for (; ticks < 2000 && !arrived; ticks++) {
            double bearing = ((bearing0 + yawGain * cbcYaw) % 360 + 360) % 360;
            double elev = elev0 + pitchGain * cbcPitch;
            yawCal.observe(bearing, true);
            pitchCal.observe(elev, false);
            AimController.Step step = AimController.step(new AimController.Pose(bearing, elev), target, 0.5, 0.5, 1, 60);
            if (step.arrived()) { arrived = true; break; }
            if (!yawCal.waiting() && Math.abs(step.dBearing()) > 1e-9) {
                double d = yawCal.calibrated() ? step.dBearing() : Math.max(-1, Math.min(1, step.dBearing()));
                yawCal.commanded(bearing, d * yawCal.sign());
                cbcYaw += d * yawCal.sign();
            }
            if (!pitchCal.waiting() && Math.abs(step.dElevation()) > 1e-9) {
                double d = pitchCal.calibrated() ? step.dElevation() : Math.max(-1, Math.min(1, step.dElevation()));
                pitchCal.commanded(elev, d * pitchCal.sign());
                cbcPitch += d * pitchCal.sign();
            }
        }
        check(arrived, "the loop reaches the target even with an inverted yaw (ticks " + ticks + ")");
        check(yawCal.sign() == -1 && pitchCal.sign() == 1, "and learned both signs");
        check(ticks < 200, "in reasonable time at 0.5 degrees per tick: " + ticks);
    }

    private static boolean near(double a, double b) { return Math.abs(a - b) < 1e-9; }

    private static void check(boolean condition, String message) {
        if (!condition) throw new AssertionError("FAILED: " + message);
    }
}
