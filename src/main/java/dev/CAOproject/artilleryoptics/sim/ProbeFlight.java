// Artillery Optics: hobby Minecraft 1.20.1 (Fabric) mod, addon for Create Big Cannons.
// Cannons, targets, probes and firing solutions here are in-game blocks, entities and coordinates only.
package dev.CAOproject.artilleryoptics.sim;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** One invisible, non-entity projectile simulation. */
public final class ProbeFlight {
    public enum Status { ACTIVE, IMPACTED, UNLOADED_BOUNDARY, RANGE_LIMIT, TIME_LIMIT }

    /** Azimuth offsets from the probe's horizontal heading. */
    private static final double[] AZIMUTH_FAN_DEGREES = {-40, -20, 0, 20, 40};
    /**
     * Absolute pitch below the horizon, not relative to the velocity: a climbing probe must still look at
     * the ground ahead and below it, and the shallow ray catches ridges at the probe's own altitude.
     * 5 azimuths x 3 pitches = 15 rays per scan.
     */
    private static final double[] PITCH_FAN_DEGREES = {-60, -25, -5};

    private final int id;
    private final BallisticProfile profile;
    private final ProbeSettings settings;
    private final List<ProbeObservation> observations = new ArrayList<>();
    private final List<Vec3d> path = new ArrayList<>();
    private static final int MAX_PATH_POINTS = 1500;
    private final Set<String> observedSurfaceKeys = new HashSet<>();

    private Vec3d position;
    private Vec3d velocity;
    private Status status = Status.ACTIVE;
    private int ageTicks;
    private double distanceTravelled;
    private long finishedAtTick = -1;
    private final double launchElevationDegrees;
    private int band = -1;
    private double targetRange = Double.NaN;
    private int salvoId = -1;

    public ProbeFlight(int id, Vec3d origin, Vec3d initialVelocity,
                       BallisticProfile profile, ProbeSettings settings) {
        if (initialVelocity.lengthSquared() < 1.0e-12) {
            throw new IllegalArgumentException("Probe initial velocity must be non-zero");
        }
        this.id = id;
        this.position = origin;
        this.velocity = initialVelocity;
        this.profile = profile;
        this.settings = settings;
        this.path.add(origin);
        this.launchElevationDegrees = Math.toDegrees(Math.atan2(initialVelocity.y(),
            Math.hypot(initialVelocity.x(), initialVelocity.z())));
    }

    public void tick(ProbeWorld world, long worldTick) {
        if (status != Status.ACTIVE) return;
        if (!world.isLoaded(position)) {
            finish(Status.UNLOADED_BOUNDARY, worldTick);
            return;
        }

        double fluidDrag = Math.max(0.0, world.fluidDragAt(position));
        Vec3d acceleration = CbcPhysics.forces(profile, velocity, fluidDrag);
        Vec3d sweepEnd = CbcPhysics.collisionSweepEnd(position, velocity, acceleration);
        ProbeWorld.TraceResult collision = world.traceBlocks(position, sweepEnd);

        if (collision.status() == ProbeWorld.TraceStatus.UNLOADED) {
            finish(Status.UNLOADED_BOUNDARY, worldTick);
            return;
        }
        if (collision.status() == ProbeWorld.TraceStatus.HIT) {
            if (collision.hitPosition() != null) {
                distanceTravelled += position.distanceTo(collision.hitPosition());
                position = collision.hitPosition();
                recordPath();
                scan(world, worldTick);
            }
            finish(Status.IMPACTED, worldTick);
            return;
        }

        Vec3d next = CbcPhysics.nextPosition(position, velocity, acceleration);
        distanceTravelled += position.distanceTo(next);
        position = next;
        velocity = CbcPhysics.nextVelocity(velocity, acceleration);
        ageTicks++;
        recordPath();

        if (ageTicks % settings.observationIntervalTicks() == 0) {
            scan(world, worldTick);
        }
        if (distanceTravelled >= settings.maximumFlightDistance()) {
            finish(Status.RANGE_LIMIT, worldTick);
        } else if (ageTicks >= settings.maximumFlightTicks()) {
            finish(Status.TIME_LIMIT, worldTick);
        }
    }

    private void scan(ProbeWorld world, long worldTick) {
        if (observations.size() >= settings.maximumObservationsPerProbe()) return;

        // Heading = horizontal direction of travel; rays are laid out around it, below the horizon.
        Vec3d heading = new Vec3d(velocity.x(), 0, velocity.z());
        heading = heading.lengthSquared() < 1.0e-12 ? new Vec3d(0, 0, 1) : heading.normalize();
        Vec3d right = Vec3d.UP.cross(heading).normalize();

        for (double azimuth : AZIMUTH_FAN_DEGREES) {
            for (double pitch : PITCH_FAN_DEGREES) {
                if (observations.size() >= settings.maximumObservationsPerProbe()) return;
                double h = Math.toRadians(azimuth);
                double p = Math.toRadians(pitch);
                Vec3d direction = heading.multiply(Math.cos(h) * Math.cos(p))
                    .add(right.multiply(Math.sin(h) * Math.cos(p)))
                    .add(Vec3d.UP.multiply(Math.sin(p))).normalize();
                Vec3d end = position.add(direction.multiply(settings.observationRange()));
                ProbeWorld.TraceResult result = world.traceBlocks(position, end);
                if (result.status() != ProbeWorld.TraceStatus.HIT || result.hitPosition() == null) continue;

                Vec3d hit = result.hitPosition();
                String key = ((int) Math.floor(hit.x())) + ":" + ((int) Math.floor(hit.y())) + ":"
                    + ((int) Math.floor(hit.z()));
                if (!observedSurfaceKeys.add(key)) continue;
                observations.add(new ProbeObservation(id, worldTick, position, hit,
                    result.blockId(), position.distanceTo(hit)));
            }
        }
    }

    private void recordPath() {
        if (path.size() < MAX_PATH_POINTS) path.add(position);
    }

    private void finish(Status finalStatus, long worldTick) {
        status = finalStatus;
        finishedAtTick = worldTick;
    }

    public int id() { return id; }
    /** Range band index (0 = Near .. 4 = Extended) this probe was planned for, or -1 for the legacy fan. */
    public int band() { return band; }
    public void setBand(int band) { this.band = band; }
    /** The salvo this probe belongs to, or -1 when it was created outside a salvo. */
    public int salvoId() { return salvoId; }
    public void setSalvoId(int salvoId) { this.salvoId = salvoId; }
    /** Level-ground range this probe was planned for, or NaN when it was not planned for one. */
    public double targetRange() { return targetRange; }
    public void setTargetRange(double targetRange) { this.targetRange = targetRange; }
    /** Launch elevation above the horizon in degrees (negative = downward). */
    public double launchElevationDegrees() { return launchElevationDegrees; }
    public Vec3d position() { return position; }
    public Vec3d velocity() { return velocity; }
    public Status status() { return status; }
    public boolean active() { return status == Status.ACTIVE; }
    public int ageTicks() { return ageTicks; }
    public double distanceTravelled() { return distanceTravelled; }
    public long finishedAtTick() { return finishedAtTick; }
    /** Position after every simulated tick, starting at the muzzle; ends at the impact point on impact. */
    public List<Vec3d> path() { return Collections.unmodifiableList(path); }
    public List<ProbeObservation> observations() { return Collections.unmodifiableList(observations); }
}
