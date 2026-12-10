// Artillery Optics: hobby Minecraft 1.20.1 (Fabric) mod, addon for Create Big Cannons.
// Cannons, targets, probes and firing solutions here are in-game blocks, entities and coordinates only.
package dev.CAOproject.artilleryoptics.integration.cbc;

import java.lang.reflect.Field;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import dev.CAOproject.artilleryoptics.sim.BallisticProfile;
import dev.CAOproject.artilleryoptics.sim.ProbeInput;
import dev.CAOproject.artilleryoptics.sim.Vec3d;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.fluid.FluidState;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.structure.StructureTemplate.StructureBlockInfo;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import rbasamoyai.createbigcannons.CBCTags.CBCBlockTags;
import rbasamoyai.createbigcannons.cannon_control.cannon_mount.CannonMountBlockEntity;
import rbasamoyai.createbigcannons.cannon_control.contraption.MountedBigCannonContraption;
import rbasamoyai.createbigcannons.cannon_control.contraption.PitchOrientedContraptionEntity;
import rbasamoyai.createbigcannons.cannons.big_cannons.BigCannonBehavior;
import rbasamoyai.createbigcannons.cannons.big_cannons.BigCannonBlock;
import rbasamoyai.createbigcannons.cannons.big_cannons.IBigCannonBlockEntity;
import rbasamoyai.createbigcannons.cannons.big_cannons.cannon_end.BigCannonEnd;
import rbasamoyai.createbigcannons.munitions.AbstractCannonProjectile;
import rbasamoyai.createbigcannons.munitions.big_cannon.AbstractBigCannonProjectile;
import rbasamoyai.createbigcannons.munitions.big_cannon.ProjectileBlock;
import rbasamoyai.createbigcannons.munitions.big_cannon.propellant.BigCannonPropellantBlock;
import rbasamoyai.createbigcannons.munitions.big_cannon.propellant.IntegratedPropellantProjectile;
import rbasamoyai.createbigcannons.munitions.config.DimensionMunitionProperties;
import rbasamoyai.createbigcannons.munitions.config.DimensionMunitionPropertiesHandler;
import rbasamoyai.createbigcannons.munitions.config.FluidDragHandler;
import rbasamoyai.createbigcannons.munitions.config.components.BallisticPropertiesComponent;

/**
 * Everything that touches Create Big Cannons 5.8.2 lives in this class.
 *
 * {@link #snapshot} is a read-only mirror of {@code MountedBigCannonContraption.fireShot()}'s
 * happy path: it walks the loaded cannon exactly like fireShot does, but never consumes a block,
 * never rolls a failure/squib, and never spawns the projectile entity it builds for reference.
 * Random failures, barrel-travel squibs and the muzzle-obstruction check are deliberately not simulated.
 */
public final class CbcBridge {
    private static final Method BALLISTICS = protectedMethod(AbstractCannonProjectile.class, "getBallisticProperties");
    /** PropellantContext is a protected nested class, so its public static safeLoad() is reached reflectively. */
    private static final Method SAFE_LOAD = safeLoadMethod();
    private static final Method FORCES = protectedMethod(AbstractCannonProjectile.class, "getForces",
        net.minecraft.util.math.Vec3d.class, net.minecraft.util.math.Vec3d.class);

    private CbcBridge() {}

    /** Everything the probe system and the debug commands need from one mounted cannon. */
    public record Snapshot(
        ProbeInput input,
        String projectileName,
        float chargesUsed,
        float stress,
        int maxSafeCharges,
        boolean overloaded,
        /** CBC's accumulated spread value, the argument passed to shoot(). */
        float spread,
        /** Largest per-axis deviation, in degrees, that vanilla shoot() applies for this spread. */
        float maxScatterDegrees,
        /** Lowest elevation the cannon can aim, degrees (negative when it can depress). */
        float minElevationDegrees,
        /** Highest elevation the cannon can aim, capped at CBC's 60 degree maximum. */
        float maxElevationDegrees,
        /** Unspawned reference projectile. Never add it to a world. */
        AbstractBigCannonProjectile referenceProjectile
    ) {}

    public record Outcome(Snapshot snapshot, String error) {
        public static Outcome ok(Snapshot s) { return new Outcome(s, null); }
        public static Outcome fail(String why) { return new Outcome(null, why); }
        public boolean isOk() { return snapshot != null; }
    }

    // ---------------------------------------------------------------- snapshot

    public static Outcome snapshot(ServerWorld world, CannonMountBlockEntity mount) {
        PitchOrientedContraptionEntity entity = mount.getContraption();
        if (entity == null) return Outcome.fail("The mount has no assembled cannon.");
        if (!(entity.getContraption() instanceof MountedBigCannonContraption cannon)) {
            return Outcome.fail("Only big cannons are supported.");
        }
        if (cannon.isDropMortar()) return Outcome.fail("Drop mortars are not supported.");

        Direction orientation = cannon.initialOrientation();
        Map<BlockPos, StructureBlockInfo> blocks = cannon.getBlocks();
        Map<BlockPos, BlockEntity> blockEntities = cannon.presentBlockEntities;

        BlockPos currentPos = cannon.getStartPos().toImmutable();
        List<StructureBlockInfo> propellant = new ArrayList<>();
        List<StructureBlockInfo> projectileBlocks = new ArrayList<>();
        AbstractBigCannonProjectile projectile = null;
        float charges = 0.0F;
        float stress = 0.0F;
        float spread = 0.0F;
        int count = 0;
        float spreadSub = materialValue(cannon, "spreadReductionPerBarrel");
        float minSpread = minimumSpread(cannon);

        while (blockEntities.get(currentPos) instanceof IBigCannonBlockEntity cbe) {
            BigCannonBehavior behavior = cbe.cannonBehavior();
            StructureBlockInfo contained = behavior.block();
            StructureBlockInfo cannonInfo = blocks.get(currentPos);
            if (cannonInfo == null) break;
            Block block = contained.state().getBlock();

            if (contained.state().isAir()) {
                if (count == 0) return Outcome.fail("Nothing is loaded at the breech.");
                if (projectile == null) {
                    if (projectileBlocks.isEmpty()) charges = Math.max(charges - 1.0F, 0.0F); // air gap
                    else return Outcome.fail("Gap inside the projectile.");
                } else if (cannonInfo.state().isIn(CBCBlockTags.REDUCES_SPREAD)) {
                    spread = Math.max(spread - spreadSub, minSpread); // barrel travel
                }
            } else if (block instanceof BigCannonPropellantBlock cpropel && !(block instanceof ProjectileBlock<?>)) {
                if (count == 0 && !cpropel.canBeIgnited(contained, orientation)) {
                    return Outcome.fail("The propellant at the breech cannot be ignited.");
                }
                propellant.add(contained);
                if (!safeLoad(List.copyOf(propellant), orientation)) {
                    return Outcome.fail("Invalid propellant arrangement.");
                }
                charges += Math.max(0.0F, cpropel.getChargePower(contained));
                stress += cpropel.getStressOnCannon(contained);
                spread += cpropel.getSpread(contained);
            } else if (block instanceof ProjectileBlock<?> projBlock && projectile == null) {
                projectileBlocks.add(contained);
                if (!validProjectileSoFar(projectileBlocks, orientation)) return Outcome.fail("Invalid projectile arrangement.");
                if (cannonInfo.state().isIn(CBCBlockTags.REDUCES_SPREAD)) {
                    spread = Math.max(spread - spreadSub, minSpread);
                }
                if (projBlock.isComplete(projectileBlocks, orientation)) {
                    projectile = projBlock.getProjectile(world, projectileBlocks);
                    charges += projectile.addedChargePower();
                    if (charges <= 0.0F || charges < projectile.minimumChargePower()) {
                        return Outcome.fail("Not enough propellant (the shell would squib).");
                    }
                }
            } else {
                return Outcome.fail("Unrecognised block in the barrel.");
            }

            currentPos = currentPos.offset(orientation);
            BlockState cannonState = cannonInfo.state();
            if (cannonState.getBlock() instanceof BigCannonBlock bc
                && bc.getOpeningType(world, cannonState, currentPos) == BigCannonEnd.OPEN) {
                count++;
            }
        }

        if (projectile == null && !projectileBlocks.isEmpty()) {
            if (!(projectileBlocks.get(0).state().getBlock() instanceof ProjectileBlock<?> projBlock)) {
                return Outcome.fail("Invalid projectile arrangement.");
            }
            int remaining = projBlock.getExpectedSize() - projectileBlocks.size();
            if (remaining < 1) return Outcome.fail("Invalid projectile arrangement.");
            for (int i = 0; i < remaining; i++) {
                StructureBlockInfo extra = blocks.get(currentPos);
                if (extra == null) return Outcome.fail("Projectile is incomplete.");
                projectileBlocks.add(extra);
                if (!validProjectileSoFar(projectileBlocks, orientation)) return Outcome.fail("Invalid projectile arrangement.");
                currentPos = currentPos.offset(orientation);
            }
            if (!projBlock.isComplete(projectileBlocks, orientation)) return Outcome.fail("Projectile is incomplete.");
            projectile = projBlock.getProjectile(world, projectileBlocks);
            charges += projectile.addedChargePower();
            if (charges <= 0.0F || charges < projectile.minimumChargePower()) {
                return Outcome.fail("Not enough propellant (the shell would squib).");
            }
        }
        if (projectile == null) return Outcome.fail("No projectile is loaded.");

        // Muzzle pose, exactly as fireShot() derives it.
        net.minecraft.util.math.Vec3d spawn = entity.toGlobalVector(
            net.minecraft.util.math.Vec3d.ofCenter(currentPos.offset(orientation)), 0.0F);
        net.minecraft.util.math.Vec3d dir = spawn.subtract(
            entity.toGlobalVector(net.minecraft.util.math.Vec3d.ofCenter(BlockPos.ORIGIN), 0.0F)).normalize();
        spawn = spawn.subtract(dir.multiply(2.0));

        if (charges < minSpread) charges = minSpread;

        if (projectile instanceof IntegratedPropellantProjectile integ && !projectileBlocks.isEmpty()) {
            List<StructureBlockInfo> withProjectile = new ArrayList<>(propellant);
            withProjectile.add(projectileBlocks.get(0));
            if (!safeLoad(List.copyOf(withProjectile), orientation)) {
                return Outcome.fail("Invalid integrated propellant arrangement.");
            }
            charges += Math.max(0.0F, integ.getChargePower());
            stress += integ.getStressOnCannon();
            spread += integ.getSpread();
        }

        int maxSafe = cannon.getMaxSafeCharges();
        BallisticProfile profile = profileOf(world, projectile);
        ProbeInput input = new ProbeInput(mountKey(world, mount.getPos()), fromMc(spawn), fromMc(dir), charges, profile);
        return Outcome.ok(new Snapshot(input, projectile.getType().getTranslationKey(), charges, stress,
            maxSafe, stress > maxSafe, spread, maxScatterDegrees(spread), -entity.maximumDepression(),
            Math.min(entity.maximumElevation(), 60.0F), projectile));
    }

    /** For aiming: what is really loaded, or the reference load when the cannon holds no complete shot. */
    public static Outcome solving(ServerWorld world, CannonMountBlockEntity mount) {
        Outcome loaded = snapshot(world, mount);
        return loaded.isOk() ? loaded : reference(world, mount);
    }

    /**
     * The reference load: the same muzzle and bore as a real shot, but the launch speed and the shell come from the reference
     * configuration and the barrel, never from what is loaded. Probes, the sight's ranges and the Coordinator's reach use
     * this, so they work on an empty cannon and do not change when the propellant changes. Read-only; the projectile is never spawned.
     */
    public static Outcome reference(ServerWorld world, CannonMountBlockEntity mount) {
        PitchOrientedContraptionEntity entity = mount.getContraption();
        if (entity == null) return Outcome.fail("The mount has no assembled cannon.");
        if (!(entity.getContraption() instanceof MountedBigCannonContraption cannon)) return Outcome.fail("Only big cannons are supported.");
        if (cannon.isDropMortar()) return Outcome.fail("Drop mortars are not supported.");
        ReferenceConfig.Values cfg = ReferenceConfig.get();

        Direction orientation = cannon.initialOrientation();
        BlockPos pos = cannon.getStartPos().toImmutable();
        int cells = 0;
        while (cannon.presentBlockEntities.get(pos) instanceof IBigCannonBlockEntity) {
            cells++;
            pos = pos.offset(orientation);
        }
        if (cells == 0) return Outcome.fail("The cannon has no barrel blocks.");
        net.minecraft.util.math.Vec3d spawn = entity.toGlobalVector(net.minecraft.util.math.Vec3d.ofCenter(pos.offset(orientation)), 0.0F);
        net.minecraft.util.math.Vec3d dir = spawn.subtract(entity.toGlobalVector(
            net.minecraft.util.math.Vec3d.ofCenter(BlockPos.ORIGIN), 0.0F)).normalize();
        spawn = spawn.subtract(dir.multiply(2.0));

        net.minecraft.util.Identifier shellId = net.minecraft.util.Identifier.tryParse(cfg.shell());
        net.minecraft.entity.EntityType<?> type = shellId == null ? null : net.minecraft.registry.Registries.ENTITY_TYPE.getOrEmpty(shellId).orElse(null);
        net.minecraft.entity.Entity created = type == null ? null : type.create(world);
        if (!(created instanceof AbstractBigCannonProjectile projectile)) {
            return Outcome.fail("Reference shell '" + cfg.shell() + "' is not a big cannon projectile (config/artillery_optics/artillery_optics.json, section reference).");
        }
        int maxSafe = cannon.getMaxSafeCharges();
        dev.CAOproject.artilleryoptics.reference.ReferenceLoad load = dev.CAOproject.artilleryoptics.reference.ReferenceLoad.of(
            cfg.charges(), cells, maxSafe, cfg.powerPerCharge(), cfg.speedOverride());
        if (!load.usable()) return Outcome.fail("Reference load has no launch speed (barrel " + cells + " cells, " + cfg.charges() + " charges at " + cfg.powerPerCharge() + " per charge).");
        float spread = minimumSpread(cannon);
        BallisticProfile profile = profileOf(world, projectile);
        ProbeInput input = new ProbeInput(mountKey(world, mount.getPos()), fromMc(spawn), fromMc(dir), load.launchSpeed(), profile);
        return Outcome.ok(new Snapshot(input, projectile.getType().getTranslationKey(), (float) load.launchSpeed(), 0.0F, maxSafe, false,
            spread, maxScatterDegrees(spread), -entity.maximumDepression(), Math.min(entity.maximumElevation(), 60.0F), projectile));
    }

    @SuppressWarnings("unchecked")
    private static boolean safeLoad(List<StructureBlockInfo> propellant, Direction orientation) {
        return (Boolean) invoke(SAFE_LOAD, null, propellant, orientation);
    }

    private static Method safeLoadMethod() {
        try {
            Class<?> ctx = Class.forName(
                "rbasamoyai.createbigcannons.cannon_control.contraption.MountedBigCannonContraption$PropellantContext",
                true, MountedBigCannonContraption.class.getClassLoader());
            Method m = ctx.getDeclaredMethod("safeLoad", List.class, Direction.class);
            m.setAccessible(true);
            return m;
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException("CBC changed: PropellantContext.safeLoad not found; targets CBC 5.8.2", e);
        }
    }

    /** True when a big cannon is assembled on the mount (a contraption of the big cannon kind, drop mortars included). */
    public static boolean isAssembledBigCannon(CannonMountBlockEntity mount) {
        PitchOrientedContraptionEntity entity = mount.getContraption();
        return entity != null && entity.getContraption() instanceof MountedBigCannonContraption;
    }

    /**
     * What a loaded mount says about its cannon. ASSEMBLED: a big cannon contraption is attached. ABSENT: positive evidence that
     * there is none (a different contraption, or the mount reports it is not running). UNRESOLVED_RUNNING: no contraption entity is
     * available now but the mount says it is running (the entity is simply not loaded). UNRESOLVED_UNKNOWN: no contraption entity
     * and the running state could not be read. Only ABSENT is evidence of disassembly.
     */
    public enum Assembly { ASSEMBLED, ABSENT, UNRESOLVED_RUNNING, UNRESOLVED_UNKNOWN }

    public static Assembly assembly(CannonMountBlockEntity mount) {
        PitchOrientedContraptionEntity entity = mount.getContraption();
        if (entity != null && entity.getContraption() instanceof MountedBigCannonContraption) return Assembly.ASSEMBLED;
        // Anything else (no entity yet, or an entity whose contraption has not been read back yet after a chunk reload) is only evidence
        // of disassembly when the mount itself says it is not running. This keeps a cannon registered while its chunk comes back.
        Boolean running = isRunning(mount);
        if (running == null) return Assembly.UNRESOLVED_UNKNOWN;
        return running ? Assembly.UNRESOLVED_RUNNING : Assembly.ABSENT;
    }

    private static boolean runningResolved;
    private static Method runningMethod;

    /** The mount's own running flag by reflection (isRunning on the mount or its superclasses), or null when it cannot be read. */
    private static synchronized Boolean isRunning(CannonMountBlockEntity mount) {
        if (!runningResolved) {
            runningResolved = true;
            for (Class<?> c = CannonMountBlockEntity.class; c != null && runningMethod == null; c = c.getSuperclass()) {
                try {
                    Method m = c.getDeclaredMethod("isRunning");
                    if (m.getReturnType() == boolean.class) { m.setAccessible(true); runningMethod = m; }
                } catch (NoSuchMethodException ignored) { }
            }
            dev.CAOproject.artilleryoptics.ArtilleryOptics.LOGGER.info("[identity] mount running flag: {}", runningMethod);
        }
        if (runningMethod == null) return null;
        try {
            return (Boolean) runningMethod.invoke(mount);
        } catch (ReflectiveOperationException | RuntimeException e) {
            return null;
        }
    }

    public static String mountKey(ServerWorld world, BlockPos pos) {
        return world.getRegistryKey().getValue() + ":" + pos.getX() + "," + pos.getY() + "," + pos.getZ();
    }

    /** Vanilla Projectile.shoot() offsets each axis of the unit direction by up to 0.0172275 * spread. */
    public static float maxScatterDegrees(float spread) {
        return (float) Math.toDegrees(Math.atan(0.0172275 * spread));
    }

    /**
     * Bore direction of the assembled cannon, derived exactly like fireShot() derives it but without needing a
     * loaded round. Returns null when the mount has no assembled big cannon.
     */
    public static Vec3d bore(CannonMountBlockEntity mount) {
        PitchOrientedContraptionEntity entity = mount.getContraption();
        if (entity == null || !(entity.getContraption() instanceof MountedBigCannonContraption cannon)) return null;
        Direction orientation = cannon.initialOrientation();
        BlockPos pos = cannon.getStartPos().toImmutable();
        while (cannon.presentBlockEntities.get(pos) instanceof IBigCannonBlockEntity) {
            pos = pos.offset(orientation);
        }
        net.minecraft.util.math.Vec3d spawn = entity.toGlobalVector(
            net.minecraft.util.math.Vec3d.ofCenter(pos.offset(orientation)), 0.0F);
        net.minecraft.util.math.Vec3d dir = spawn.subtract(entity.toGlobalVector(
            net.minecraft.util.math.Vec3d.ofCenter(BlockPos.ORIGIN), 0.0F)).normalize();
        return fromMc(dir);
    }

    private static boolean validProjectileSoFar(List<StructureBlockInfo> projectileBlocks, Direction orientation) {
        List<StructureBlockInfo> copy = List.copyOf(projectileBlocks);
        for (int i = 0; i < projectileBlocks.size(); i++) {
            StructureBlockInfo info = projectileBlocks.get(i);
            if (!(info.state().getBlock() instanceof ProjectileBlock<?> pb) || !pb.isValidAddition(copy, info, i, orientation)) {
                return false;
            }
        }
        return true;
    }

    // ------------------------------------------------------- ballistic profile

    /** The same numbers AbstractCannonProjectile.getGravity()/getDragForce() read. */
    public static BallisticProfile profileOf(ServerWorld world, AbstractCannonProjectile projectile) {
        BallisticPropertiesComponent bp = (BallisticPropertiesComponent) invoke(BALLISTICS, projectile);
        DimensionMunitionProperties dim = DimensionMunitionPropertiesHandler.getProperties(world);
        double gravity = projectile.hasNoGravity() ? 0.0 : bp.gravity();
        return new BallisticProfile(gravity, bp.drag(), bp.isQuadraticDrag(),
            dim.gravityMultiplier(), dim.dragMultiplier());
    }

    /** CBC's own fluid drag at a block position (0 when the block holds no fluid). */
    public static double fluidDrag(ServerWorld world, BlockPos pos) {
        FluidState state = world.getFluidState(pos);
        return state.isEmpty() ? 0.0 : FluidDragHandler.getFluidDrag(state);
    }

    /** CBC's real getForces() on a reference projectile at an explicit state; used as a test oracle. */
    public static Vec3d realForces(AbstractCannonProjectile projectile, Vec3d position, Vec3d velocity) {
        projectile.setPosition(position.x(), position.y(), position.z());
        projectile.setVelocity(toMc(velocity));
        return fromMc((net.minecraft.util.math.Vec3d) invoke(FORCES, projectile, projectile.getPos(), projectile.getVelocity()));
    }

    // ------------------------------------------------------------------ helpers

    private static float minimumSpread(MountedBigCannonContraption cannon) {
        return materialValue(cannon, "minimumSpread");
    }

    /** Reads a numeric property of the cannon material's properties record by reflection (0 when unavailable). */
    private static float materialValue(MountedBigCannonContraption cannon, String property) {
        try {
            Field f = findField(cannon.getClass(), "cannonMaterial");
            f.setAccessible(true);
            Object material = f.get(cannon);
            Method propsM = material.getClass().getMethod("properties");
            propsM.setAccessible(true);
            Object props = propsM.invoke(material);
            Method spreadM = props.getClass().getMethod(property);
            spreadM.setAccessible(true);
            return ((Number) spreadM.invoke(props)).floatValue();
        } catch (ReflectiveOperationException | RuntimeException e) {
            return 0.0F; // optional floor; ignoring it only matters for near-zero charges
        }
    }

    private static Field findField(Class<?> type, String name) throws NoSuchFieldException {
        for (Class<?> c = type; c != null; c = c.getSuperclass()) {
            try { return c.getDeclaredField(name); } catch (NoSuchFieldException ignored) { }
        }
        throw new NoSuchFieldException(name);
    }

    private static Method protectedMethod(Class<?> owner, String name, Class<?>... params) {
        try {
            Method m = owner.getDeclaredMethod(name, params);
            m.setAccessible(true);
            return m;
        } catch (NoSuchMethodException e) {
            throw new IllegalStateException("CBC changed: " + owner.getSimpleName() + "." + name
                + " not found; Artillery Optics targets CBC 5.8.2", e);
        }
    }

    private static Object invoke(Method m, Object target, Object... args) {
        try {
            return m.invoke(target, args);
        } catch (IllegalAccessException e) {
            throw new IllegalStateException(e);
        } catch (InvocationTargetException e) {
            throw new IllegalStateException(e.getCause());
        }
    }

    public static Vec3d fromMc(net.minecraft.util.math.Vec3d v) { return new Vec3d(v.x, v.y, v.z); }
    public static net.minecraft.util.math.Vec3d toMc(Vec3d v) { return new net.minecraft.util.math.Vec3d(v.x(), v.y(), v.z()); }
}
