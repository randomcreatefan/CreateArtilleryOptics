// Artillery Optics: hobby Minecraft 1.20.1 (Fabric) mod, addon for Create Big Cannons.
// Cannons, targets, probes and firing solutions here are in-game blocks, entities and coordinates only.
package dev.CAOproject.artilleryoptics.integration.cbc;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

import dev.CAOproject.artilleryoptics.ArtilleryOptics;
import dev.CAOproject.artilleryoptics.sim.BallisticProfile;
import dev.CAOproject.artilleryoptics.sim.CbcPhysics;
import dev.CAOproject.artilleryoptics.sim.Vec3d;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.entity.Entity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;
import rbasamoyai.createbigcannons.munitions.AbstractCannonProjectile;

/**
 * Real-shell oracle. Arm it, fire any big cannon, and the first CBC projectile that enters the
 * world is recorded every tick. When it is removed (impact/despawn) the recording is replayed
 * through {@link CbcPhysics} starting from the shell's actual spawn position and velocity
 * (which removes random spread from the comparison) and the deviation is reported.
 *
 * The replay is free flight with no collision, so only the part of the trajectory before impact is
 * meaningful; the report says where the real shell stopped following the free-flight curve.
 */
public final class PhysicsValidator {
    private static final int MAX_TICKS = 1200;
    private static final double DEVIATION_THRESHOLD = 0.05; // blocks

    private static Consumer<String> pendingReport;
    private static Recording active;
    private static boolean registered;

    private PhysicsValidator() {}

    private static final class Recording {
        final AbstractCannonProjectile entity;
        final ServerWorld world;
        final BallisticProfile profile;
        final Consumer<String> report;
        final List<Vec3d> positions = new ArrayList<>();
        final List<Vec3d> velocities = new ArrayList<>();

        Recording(AbstractCannonProjectile entity, ServerWorld world, BallisticProfile profile, Consumer<String> report) {
            this.entity = entity;
            this.world = world;
            this.profile = profile;
            this.report = report;
        }

        void sample() {
            positions.add(CbcBridge.fromMc(entity.getPos()));
            velocities.add(CbcBridge.fromMc(entity.getVelocity()));
        }
    }

    public static void register() {
        if (registered) return;
        registered = true;

        ServerEntityEvents.ENTITY_LOAD.register((Entity entity, ServerWorld world) -> {
            if (pendingReport == null || active != null) return;
            if (!(entity instanceof AbstractCannonProjectile projectile)) return;
            BallisticProfile profile;
            try {
                profile = CbcBridge.profileOf(world, projectile);
            } catch (RuntimeException e) {
                return;
            }
            active = new Recording(projectile, world, profile, pendingReport);
            pendingReport = null;
            active.sample(); // index 0: state at spawn, after shoot()
            active.report.accept("Validator: recording shell " + projectile.getType().getTranslationKey()
                + " at speed " + String.format("%.3f", active.velocities.get(0).length()) + " b/t.");
        });

        ServerTickEvents.END_WORLD_TICK.register(world -> {
            Recording r = active;
            if (r == null || r.world != world) return;
            if (!r.entity.isRemoved() && r.positions.size() < MAX_TICKS) {
                r.sample();
                return;
            }
            active = null;
            try {
                r.report.accept(analyse(r));
            } catch (RuntimeException e) {
                ArtilleryOptics.LOGGER.error("Validator failed", e);
                r.report.accept("Validator failed: " + e);
            }
        });
    }

    /** Arms the validator for the next CBC projectile that enters any world. */
    public static void arm(Consumer<String> report) {
        active = null;
        pendingReport = report;
    }

    public static boolean isArmedOrRecording() {
        return pendingReport != null || active != null;
    }

    private static String analyse(Recording r) {
        int n = r.positions.size();
        if (n < 3) return "Validator: shell lived only " + n + " samples; nothing to compare.";

        // Free-flight replay from the spawn state.
        List<Vec3d> simPos = new ArrayList<>();
        List<Vec3d> simVel = new ArrayList<>();
        Vec3d p = r.positions.get(0);
        Vec3d v = r.velocities.get(0);
        simPos.add(p);
        simVel.add(v);
        for (int i = 0; i < n + 3; i++) {
            double fluid = CbcBridge.fluidDrag(r.world, BlockPos.ofFloored(p.x(), p.y(), p.z()));
            Vec3d a = CbcPhysics.forces(r.profile, v, fluid);
            p = CbcPhysics.nextPosition(p, v, a);
            v = CbcPhysics.nextVelocity(v, a);
            simPos.add(p);
            simVel.add(v);
        }

        // The entity may or may not have ticked in the tick it spawned, so try small index shifts.
        int bestShift = 0;
        double bestMean = Double.MAX_VALUE;
        int window = Math.min(n, 20);
        for (int shift = -1; shift <= 2; shift++) {
            double sum = 0;
            int used = 0;
            for (int i = 0; i < window; i++) {
                int j = i + shift;
                if (j < 0 || j >= simPos.size()) continue;
                sum += r.positions.get(i).distanceTo(simPos.get(j));
                used++;
            }
            if (used > 0 && sum / used < bestMean) {
                bestMean = sum / used;
                bestShift = shift;
            }
        }

        double maxErr = 0;
        double maxVelErr = 0;
        int firstDeviation = -1;
        for (int i = 0; i < n; i++) {
            int j = i + bestShift;
            if (j < 0 || j >= simPos.size()) continue;
            double err = r.positions.get(i).distanceTo(simPos.get(j));
            if (firstDeviation < 0 && err > DEVIATION_THRESHOLD) {
                firstDeviation = i;
                break; // after this point the shell hit something or left free flight
            }
            maxErr = Math.max(maxErr, err);
            maxVelErr = Math.max(maxVelErr, r.velocities.get(i).distanceTo(simVel.get(j)));
        }
        int clean = firstDeviation < 0 ? n : firstDeviation;
        return String.format(
            "Validator: %d ticks recorded (tick shift %+d). Free-flight match for %d ticks: "
                + "max position error %.6f blocks, max velocity error %.6f b/t.%s",
            n, bestShift, clean, maxErr, maxVelErr,
            firstDeviation < 0 ? " No deviation > " + DEVIATION_THRESHOLD + " blocks."
                : " First deviation > " + DEVIATION_THRESHOLD + " blocks at tick " + firstDeviation
                    + ". This is NOT necessarily an impact: compare it with the recorded lifetime (" + n
                    + " ticks); a shell removed on impact ends at the deviation tick, while one that keeps"
                    + " existing has stopped following free flight (e.g. it left ticking chunks).");
    }
}
