// Artillery Optics: hobby Minecraft 1.20.1 (Fabric) mod, addon for Create Big Cannons.
// Cannons, targets, probes and firing solutions here are in-game blocks, entities and coordinates only.
package dev.CAOproject.artilleryoptics.command;


import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.DoubleArgumentType;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.context.CommandContext;

import dev.CAOproject.artilleryoptics.integration.ProbeRuntime;
import dev.CAOproject.artilleryoptics.integration.cbc.CbcBridge;
import dev.CAOproject.artilleryoptics.integration.cbc.PhysicsValidator;
import dev.CAOproject.artilleryoptics.sight.BandedLaunch;
import dev.CAOproject.artilleryoptics.sight.RangesConfig;
import dev.CAOproject.artilleryoptics.sim.Ballistics;
import dev.CAOproject.artilleryoptics.sim.BallisticProfile;
import dev.CAOproject.artilleryoptics.sim.CbcPhysics;
import dev.CAOproject.artilleryoptics.sim.ProbeFlight;
import dev.CAOproject.artilleryoptics.sim.ProbeSalvoManager;
import dev.CAOproject.artilleryoptics.sim.Vec3d;
import dev.CAOproject.artilleryoptics.solution.FiringSolver;
import dev.CAOproject.artilleryoptics.solution.SolutionFormat;
import dev.CAOproject.artilleryoptics.solution.SolveResult;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.server.command.CommandManager;
import net.minecraft.server.command.ServerCommandSource;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.text.Text;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.world.chunk.WorldChunk;
import rbasamoyai.createbigcannons.cannon_control.cannon_mount.CannonMountBlockEntity;

/**
 * Development commands (permission level 2). They exist so every layer of the bridge can be
 * checked in-game before any HUD is built on top of it.
 */
public final class ArtilleryOpticsCommand {
    private static final int SEARCH_RADIUS = 6;

    private ArtilleryOpticsCommand() {}

    public static void register(CommandDispatcher<ServerCommandSource> dispatcher) {
        dispatcher.register(CommandManager.literal("artilleryoptics")
            .requires(source -> source.hasPermissionLevel(2))
            .then(CommandManager.literal("snapshot").executes(ArtilleryOpticsCommand::snapshot))
            .then(CommandManager.literal("reference").executes(ArtilleryOpticsCommand::reference))
            .then(CommandManager.literal("oracle").executes(ArtilleryOpticsCommand::oracle))
            .then(CommandManager.literal("validate").executes(ArtilleryOpticsCommand::validate))
            .then(CommandManager.literal("status").executes(ArtilleryOpticsCommand::status))
            .then(CommandManager.literal("bench")
                .executes(ctx -> bench(ctx, 1000))
                .then(CommandManager.argument("iterations", IntegerArgumentType.integer(10, 50000))
                    .executes(ctx -> bench(ctx, IntegerArgumentType.getInteger(ctx, "iterations")))))
            .then(CommandManager.literal("solve")
                .then(CommandManager.argument("x", DoubleArgumentType.doubleArg())
                    .then(CommandManager.argument("y", DoubleArgumentType.doubleArg())
                        .then(CommandManager.argument("z", DoubleArgumentType.doubleArg())
                            .executes(ArtilleryOpticsCommand::solve)))))
            .then(CommandManager.literal("probe")
                .executes(ctx -> probe(ctx, 5, false))
                .then(CommandManager.argument("count", IntegerArgumentType.integer(1, 30))
                    .executes(ctx -> probe(ctx, IntegerArgumentType.getInteger(ctx, "count"), false)))
                .then(CommandManager.literal("fan")
                    .executes(ctx -> probe(ctx, 5, true))
                    .then(CommandManager.argument("count", IntegerArgumentType.integer(1, 30))
                        .executes(ctx -> probe(ctx, IntegerArgumentType.getInteger(ctx, "count"), true))))));
    }

    // ---------------------------------------------------------------- commands

    private static int snapshot(CommandContext<ServerCommandSource> ctx) {
        CbcBridge.Outcome outcome = capture(ctx);
        if (outcome == null) return 0;
        CbcBridge.Snapshot s = outcome.snapshot();
        BallisticProfile p = s.input().ballisticProfile();
        say(ctx, "Projectile: " + s.projectileName());
        say(ctx, String.format("Launch speed (chargesUsed): %.3f b/t, stress %.2f / max safe %d%s",
            s.chargesUsed(), s.stress(), s.maxSafeCharges(), s.overloaded() ? "  [OVERLOADED: real shot may burst]" : ""));
        say(ctx, String.format("Spread: %.3f (max per-axis scatter about %.2f degrees)", s.spread(), s.maxScatterDegrees()));
        say(ctx, String.format("Cannon elevation limits: %.1f to %.1f degrees", s.minElevationDegrees(), s.maxElevationDegrees()));
        say(ctx, "Muzzle: " + fmt(s.input().muzzlePosition()) + "  bore: " + fmt(s.input().boreDirection()));
        say(ctx, String.format("Ballistics: gravity %.5f x%.3f, drag %.5f x%.3f, quadratic %s",
            p.gravity(), p.dimensionGravityMultiplier(), p.drag(), p.dimensionDragMultiplier(), p.quadraticDrag()));
        return 1;
    }

    /**
     * Firing solutions for a target point (world coordinates), from the loaded cannon's snapshot and the project's own ballistics.
     * Low and high branch, flight time, sideways scatter, reach. The target is used as given: for a block, aim at its top face height.
     */
    private static int solve(CommandContext<ServerCommandSource> ctx) {
        CbcBridge.Outcome outcome = captureReference(ctx);
        if (outcome == null) return 0;
        CbcBridge.Outcome aiming = CbcBridge.solving(ctx.getSource().getWorld(), findMount(ctx.getSource().getPlayer()));
        CbcBridge.Snapshot s = (aiming.isOk() ? aiming : outcome).snapshot();
        Vec3d target = new Vec3d(DoubleArgumentType.getDouble(ctx, "x"), DoubleArgumentType.getDouble(ctx, "y"),
            DoubleArgumentType.getDouble(ctx, "z"));
        SolveResult result = FiringSolver.solve(s.input().ballisticProfile(), s.input().chargePowerAsLaunchSpeed(),
            s.minElevationDegrees(), s.maxElevationDegrees(), s.maxScatterDegrees(), s.input().muzzlePosition(), target);
        say(ctx, String.format("Cannon %s: launch speed %.3f b/t, limits %.1f to %.1f deg, muzzle %s.", s.input().mountKey(),
            s.input().chargePowerAsLaunchSpeed(), s.minElevationDegrees(), s.maxElevationDegrees(), fmt(s.input().muzzlePosition())));
        for (String line : SolutionFormat.lines(result)) say(ctx, line);
        if (s.overloaded()) say(ctx, "Note: this load is over the safe limit; the real shot may burst.");
        return result.solved() ? 1 : 0;
    }

    /** Compares our force model with CBC's real getForces() on the reference projectile. */
    private static int oracle(CommandContext<ServerCommandSource> ctx) {
        CbcBridge.Outcome outcome = capture(ctx);
        if (outcome == null) return 0;
        CbcBridge.Snapshot s = outcome.snapshot();
        ServerWorld world = ctx.getSource().getWorld();
        BallisticProfile profile = s.input().ballisticProfile();
        Vec3d muzzle = s.input().muzzlePosition();
        Vec3d dir = s.input().boreDirection();
        double speed = s.input().chargePowerAsLaunchSpeed();

        double maxError = 0;
        int samples = 0;
        double[] speedFactors = {0.05, 0.25, 0.5, 1.0, 1.5};
        double[] heights = {0.0, 30.0, -10.0};
        double[] tilts = {-0.4, 0.0, 0.5, 0.9};
        for (double sf : speedFactors) {
            for (double dy : heights) {
                for (double tilt : tilts) {
                    Vec3d v = new Vec3d(dir.x(), dir.y() + tilt, dir.z()).normalize().multiply(speed * sf);
                    Vec3d pos = new Vec3d(muzzle.x(), muzzle.y() + dy, muzzle.z());
                    double fluid = CbcBridge.fluidDrag(world, BlockPos.ofFloored(pos.x(), pos.y(), pos.z()));
                    Vec3d ours = CbcPhysics.forces(profile, v, fluid);
                    Vec3d real = CbcBridge.realForces(s.referenceProjectile(), pos, v);
                    maxError = Math.max(maxError, ours.distanceTo(real));
                    samples++;
                }
            }
        }
        say(ctx, String.format("Oracle: %d states compared against CBC's real getForces(); max acceleration error %.3e b/t^2.",
            samples, maxError));
        say(ctx, maxError < 1.0e-9 ? "Force model matches CBC." : "MISMATCH: force model differs from CBC; do not trust probes.");
        return 1;
    }

    private static int validate(CommandContext<ServerCommandSource> ctx) {
        ServerCommandSource source = ctx.getSource();
        PhysicsValidator.arm(message -> source.getServer().execute(() ->
            source.sendFeedback(() -> Text.literal(message), false)));
        say(ctx, "Validator armed. Fire any big cannon; the first CBC projectile that spawns will be recorded.");
        return 1;
    }

    /**
     * Debug probe salvo. By default it behaves like the Designator: a banded salvo planned against the ground around the
     * cannon. With {@code fan} it launches the legacy fan around the bore elevation instead, which ignores the cannon's
     * elevation limits. Neither touches a player's magazine.
     */
    private static int probe(CommandContext<ServerCommandSource> ctx, int count, boolean fan) {
        CbcBridge.Outcome outcome = captureReference(ctx);
        if (outcome == null) return 0;
        ServerWorld world = ctx.getSource().getWorld();
        String overload = outcome.snapshot().overloaded() ? " (note: this load is over the safe limit)" : "";
        if (fan) {
            ProbeSalvoManager.LaunchResult result = ProbeRuntime.launch(world, outcome.snapshot().input(), count);
            say(ctx, "Fan probe salvo: " + result + overload);
            return result == ProbeSalvoManager.LaunchResult.LAUNCHED ? 1 : 0;
        }
        BandedLaunch.Outcome launch = BandedLaunch.launch(world, outcome.snapshot(), count);
        say(ctx, "Banded probe salvo: " + launch.kind()
            + (launch.kind() == BandedLaunch.Kind.LAUNCHED ? ", " + launch.probes() + " probes" : "")
            + (Double.isNaN(launch.groundHeight()) ? ", ground unknown (muzzle level assumed)"
                : String.format(", ground reference %.1f (%+.1f vs muzzle)", launch.groundHeight(), launch.altitude()))
            + overload);
        return launch.kind() == BandedLaunch.Kind.LAUNCHED ? 1 : 0;
    }

    /**
     * Measures what one cannon costs the server for the two per-cannon operations the sight and a Coordinator would
     * repeat: a full CBC snapshot (walks the barrel and builds a reference projectile) and the 17-entry level-range
     * table. Reports microseconds per call and a rough per-refresh cost for 150 cannons. Run it a few times; the first
     * run includes JIT warm-up, which is excluded by 200 warm-up calls.
     */
    private static int bench(CommandContext<ServerCommandSource> ctx, int iterations) {
        CbcBridge.Outcome outcome = capture(ctx);
        if (outcome == null) return 0;
        ServerWorld world = ctx.getSource().getWorld();
        CannonMountBlockEntity mount = findMount(ctx.getSource().getPlayer());
        BallisticProfile profile = outcome.snapshot().input().ballisticProfile();
        double speed = outcome.snapshot().input().chargePowerAsLaunchSpeed();

        for (int i = 0; i < 200; i++) {
            CbcBridge.snapshot(world, mount);
            rangeTable(profile, speed);
        }
        long[] snapshotNanos = new long[iterations];
        long[] tableNanos = new long[iterations];
        double sink = 0;
        for (int i = 0; i < iterations; i++) {
            long t0 = System.nanoTime();
            CbcBridge.snapshot(world, mount);
            snapshotNanos[i] = System.nanoTime() - t0;
            long t1 = System.nanoTime();
            sink += rangeTable(profile, speed);
            tableNanos[i] = System.nanoTime() - t1;
        }
        java.util.Arrays.sort(snapshotNanos);
        java.util.Arrays.sort(tableNanos);
        double snapMedian = snapshotNanos[iterations / 2] / 1000.0;
        double tableMedian = tableNanos[iterations / 2] / 1000.0;
        double snapMean = java.util.Arrays.stream(snapshotNanos).average().orElse(0) / 1000.0;
        double tableMean = java.util.Arrays.stream(tableNanos).average().orElse(0) / 1000.0;

        say(ctx, String.format("Bench scope: ONE cannon, repeated %d times after 200 warm-up calls, calculation only. Measured: CbcBridge.snapshot (barrel walk + reference projectile) and the 17-entry range table. NOT measured: cannon registry, chunk-state checks, state validation, packets, a Coordinator.", iterations));
        say(ctx, String.format("snapshot  min %.1f  median %.1f  mean %.1f  p95 %.1f  p99 %.1f  max %.1f us", snapshotNanos[0] / 1000.0,
            snapMedian, snapMean, snapshotNanos[(int) (iterations * 0.95)] / 1000.0, snapshotNanos[(int) (iterations * 0.99)] / 1000.0,
            snapshotNanos[iterations - 1] / 1000.0));
        say(ctx, String.format("range table  min %.1f  median %.1f  mean %.1f  p95 %.1f  p99 %.1f  max %.1f us", tableNanos[0] / 1000.0,
            tableMedian, tableMean, tableNanos[(int) (iterations * 0.95)] / 1000.0, tableNanos[(int) (iterations * 0.99)] / 1000.0,
            tableNanos[iterations - 1] / 1000.0));
        say(ctx, String.format("Extrapolated x150 (calculation only, cache-hot, one cannon repeated): median %.2f ms, mean %.2f ms.",
            (snapMedian + tableMedian) * 150 / 1000.0, (snapMean + tableMean) * 150 / 1000.0));
        if (sink < 0) say(ctx, "unreachable");
        return 1;
    }

    private static double rangeTable(BallisticProfile profile, double speed) {
        double total = 0;
        for (int degrees = 5; degrees <= 85; degrees += 5) total += Ballistics.levelRange(profile, speed, degrees);
        return total;
    }

    private static int status(CommandContext<ServerCommandSource> ctx) {
        CbcBridge.Outcome outcome = capture(ctx);
        if (outcome == null) return 0;
        ServerWorld world = ctx.getSource().getWorld();
        String key = outcome.snapshot().input().mountKey();
        ProbeSalvoManager manager = ProbeRuntime.manager(world);
        say(ctx, String.format("Mount %s: %d active, cooldown %.1fs, %d ray-fan surface samples (M1 legacy: unique block positions hit by the probes' 15-ray scans, at most 256 per probe; NOT sphere observations).", key,
            manager.activeCount(key), manager.cooldownRemaining(key, world.getTime()) / 20.0,
            manager.observations(key).size()));
        for (ProbeFlight probe : manager.probes(key)) {
            say(ctx, String.format("  probe %d: %s, launch %+.1f deg, age %d, travelled %.1f, at %s", probe.id(), probe.status(),
                probe.launchElevationDegrees(), probe.ageTicks(), probe.distanceTravelled(), fmt(probe.position())));
        }
        return 1;
    }

    // ----------------------------------------------------------------- helpers

    /** The reference load of the mount you look at (independent of what is loaded), or null after telling the player why not. */
    private static CbcBridge.Outcome captureReference(CommandContext<ServerCommandSource> ctx) {
        ServerPlayerEntity player = ctx.getSource().getPlayer();
        if (player == null) {
            fail(ctx, "Run this as a player (it targets the cannon mount you look at).");
            return null;
        }
        CannonMountBlockEntity mount = findMount(player);
        if (mount == null) {
            fail(ctx, "No cannon mount found: look at one or stand within " + (int) RangesConfig.linkRange() + " blocks.");
            return null;
        }
        CbcBridge.Outcome outcome = CbcBridge.reference(ctx.getSource().getWorld(), mount);
        if (!outcome.isOk()) {
            fail(ctx, outcome.error());
            return null;
        }
        return outcome;
    }

    /** Shows the reference load next to whatever is actually loaded, so power_per_charge can be calibrated. */
    private static int reference(CommandContext<ServerCommandSource> ctx) {
        CbcBridge.Outcome ref = captureReference(ctx);
        if (ref == null) return 0;
        CbcBridge.Snapshot r = ref.snapshot();
        say(ctx, String.format("Reference load (used by probes, ranges and reach; independent of what is loaded): shell %s, launch speed %.3f b/t, safe charges %d, spread %.3f, limits %.1f to %.1f deg.",
            r.projectileName(), r.chargesUsed(), r.maxSafeCharges(), r.spread(), r.minElevationDegrees(), r.maxElevationDegrees()));
        CbcBridge.Outcome loaded = CbcBridge.snapshot(ctx.getSource().getWorld(), findMount(ctx.getSource().getPlayer()));
        say(ctx, loaded.isOk()
            ? String.format("Actually loaded: %s at %.3f b/t (stress %.2f of %d safe). If this is your full load, set power_per_charge or speed_override in reference.json to make the reference match.",
                loaded.snapshot().projectileName(), loaded.snapshot().chargesUsed(), loaded.snapshot().stress(), loaded.snapshot().maxSafeCharges())
            : "Nothing usable is loaded (" + loaded.error() + "); the reference does not need it.");
        return 1;
    }

    /** Finds the mount, builds a snapshot and reports any failure to the caller. Returns null on failure. */
    private static CbcBridge.Outcome capture(CommandContext<ServerCommandSource> ctx) {
        ServerPlayerEntity player = ctx.getSource().getPlayer();
        if (player == null) {
            fail(ctx, "Run this as a player (it targets the cannon mount you look at).");
            return null;
        }
        CannonMountBlockEntity mount = findMount(player);
        if (mount == null) {
            fail(ctx, "No cannon mount found: look at one or stand within " + (int) RangesConfig.linkRange() + " blocks.");
            return null;
        }
        CbcBridge.Outcome outcome = CbcBridge.snapshot(ctx.getSource().getWorld(), mount);
        if (!outcome.isOk()) {
            fail(ctx, outcome.error());
            return null;
        }
        return outcome;
    }

    private static CannonMountBlockEntity findMount(ServerPlayerEntity player) {
        ServerWorld world = player.getServerWorld();
        HitResult hit = player.raycast(8.0, 1.0F, false);
        if (hit instanceof BlockHitResult blockHit
            && world.getBlockEntity(blockHit.getBlockPos()) instanceof CannonMountBlockEntity mount) {
            return mount;
        }
        // Search the loaded chunks' block entities within the link range; scanning every block would be hopeless at 256.
        double range = RangesConfig.linkRange();
        int chunkRadius = (int) Math.ceil(range / 16.0) + 1;
        ChunkPos origin = player.getChunkPos();
        CannonMountBlockEntity best = null;
        double bestDistance = Double.MAX_VALUE;
        for (int dx = -chunkRadius; dx <= chunkRadius; dx++) {
            for (int dz = -chunkRadius; dz <= chunkRadius; dz++) {
                WorldChunk chunk = world.getChunkManager().getWorldChunk(origin.x + dx, origin.z + dz);
                if (chunk == null) continue;
                for (BlockPos pos : chunk.getBlockEntityPositions()) {
                    if (!(chunk.getBlockEntity(pos) instanceof CannonMountBlockEntity mount)) continue;
                    double distance = player.squaredDistanceTo(net.minecraft.util.math.Vec3d.ofCenter(pos));
                    if (distance <= range * range && distance < bestDistance) {
                        bestDistance = distance;
                        best = mount;
                    }
                }
            }
        }
        return best;
    }

    private static void say(CommandContext<ServerCommandSource> ctx, String message) {
        ctx.getSource().sendFeedback(() -> Text.literal(message), false);
    }

    private static void fail(CommandContext<ServerCommandSource> ctx, String message) {
        ctx.getSource().sendError(Text.literal(message));
    }

    private static String fmt(Vec3d v) {
        return String.format("(%.2f, %.2f, %.2f)", v.x(), v.y(), v.z());
    }
}
