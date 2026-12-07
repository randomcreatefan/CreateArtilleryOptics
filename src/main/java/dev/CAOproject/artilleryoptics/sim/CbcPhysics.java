// Artillery Optics: hobby Minecraft 1.20.1 (Fabric) mod, addon for Create Big Cannons.
// Cannons, targets, probes and firing solutions here are in-game blocks, entities and coordinates only.
package dev.CAOproject.artilleryoptics.sim;

/**
 * Standalone reimplementation of CBC 5.11.3's ballistic force and movement equations.
 * This deliberately does not call Entity.tick(), CBC collision/damage code, or RPL.
 */
public final class CbcPhysics {
    private CbcPhysics() {}

    public static Vec3d forces(BallisticProfile profile, Vec3d velocity, double fluidDrag) {
        double speed = velocity.length();
        double dragDensity = profile.dimensionDragMultiplier() + Math.max(0.0, fluidDrag);
        double drag = profile.drag() * dragDensity * speed;
        if (profile.quadraticDrag()) {
            drag *= speed;
        }
        drag = Math.min(drag, speed);

        Vec3d dragAcceleration = velocity.normalize().multiply(-drag);
        double gravity = profile.gravity() * profile.dimensionGravityMultiplier();
        return dragAcceleration.add(new Vec3d(0.0, gravity, 0.0));
    }

    /** CBC's normal per-tick position integration: p + v + a/2. */
    public static Vec3d nextPosition(Vec3d position, Vec3d velocity, Vec3d acceleration) {
        return position.add(velocity).add(acceleration.multiply(0.5));
    }

    /** CBC's normal per-tick velocity integration: v + a. */
    public static Vec3d nextVelocity(Vec3d velocity, Vec3d acceleration) {
        return velocity.add(acceleration);
    }

    /** CBC sweeps collision along v + a before applying the half-acceleration position update. */
    public static Vec3d collisionSweepEnd(Vec3d position, Vec3d velocity, Vec3d acceleration) {
        return position.add(velocity).add(acceleration);
    }
}
