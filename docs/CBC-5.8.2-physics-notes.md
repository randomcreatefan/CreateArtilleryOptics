# CBC 5.8.2 physics notes (Minecraft 1.20.1 Fabric)

> **Context:** a hobby Minecraft 1.20.1 (Fabric) addon for the Create Big Cannons mod. Everything here is game mechanics: in-game items, blocks, block units and tick timing. No real-world systems are modelled or referenced.

Source of truth: the decompiled `createbigcannons-5.8.2-mc.1.20.1-fabric.jar` that runs in the pack
(Vineflower), not upstream tags. Class names below are CBC's own (unmapped).

## AbstractCannonProjectile

- `getForces(pos, vel) = -normalize(vel) * getDragForce() + (0, getGravity(), 0)`. Position is unused.
- `getGravity() = hasNoGravity() ? 0 : ballistics.gravity * dimension.gravityMultiplier`.
- `getDragForce()`: `drag = ballistics.drag * density * |v|`, times `|v|` again if `isQuadraticDrag()`,
  where `density = dimension.dragMultiplier + FluidDragHandler.getFluidDrag(fluidState at blockPosition())`
  (fluid term only when the fluid state is non-empty). Result is capped: `min(drag, |v|)`.
- Movement per tick: `a = getForces(p, v); p' = p + v + a/2; v' = v + a`.
- Collision sweep (`clipAndDamage`) runs along `p -> p + (v + a)` (NOT the actual `a/2` movement), up to 100
  iterations, with penetration. Probes stop at the first block instead.
- Defaults: `DimensionMunitionPropertiesHandler` -> gravity 1.0, drag 1.0; `BallisticPropertiesComponent.fromJson`
  gravity default -0.05 (clamped <= 0), drag default 0 (clamped >= 0). All are datapack-driven and synced to clients.
- `getBallisticProperties()` is `protected abstract`; each concrete shell reads its own handler
  (e.g. solid shot: `INERT_BIG_CANNON_PROJECTILE.getPropertiesOf(this).ballistics()`). The bridge reads it by
  reflection from an unspawned reference projectile.

## MountedBigCannonContraption.fireShot()

- Walks from `startPos` along `initialOrientation` while the block entity is an `IBigCannonBlockEntity`.
- `count` counts open cannon ends passed (`BigCannonBlock.getOpeningType(...) == OPEN`, evaluated on the
  already-advanced position). Empty breech (`count == 0`) or unignitable breech propellant aborts the shot.
- Propellant: `PropellantContext.safeLoad(list, orientation)`, then `chargesUsed += max(0, getChargePower(info))`.
- Air gap before the projectile: `chargesUsed = max(chargesUsed - 1, 0)`.
- Projectile: `ProjectileBlock.getProjectile(level, blocks)`, then `chargesUsed += projectile.addedChargePower()`.
  Squib if `chargesUsed <= 0` or below `minimumChargePower()`.
- `chargesUsed` is floored at the material's `minimumSpread`; integrated propellant shells add their own charge.
- Muzzle pose: `spawn = toGlobal(centre of (endPos + orientation))`, `dir = normalize(spawn - toGlobal(centre of origin))`,
  then **`spawn -= dir * 2.0`**. The direction is derived from the contraption geometry, not from pitch/yaw.
- Launch: `projectile.shoot(dir, chargesUsed, spread)`. Mean muzzle speed is `chargesUsed` blocks/tick; `spread`
  adds random divergence, so probes are mean trajectories.

## Not simulated by the probe bridge

Random failures (burst, squib in barrel, failure to ignite), the muzzle-obstruction check, recoil, penetration,
ricochet, entity collisions, and autocannons / fixed mounts.

## Licensing

CBC source is MIT; its handmade models and textures are CC BY-NC-SA 4.0. Artillery Optics reimplements
equations and calls CBC's public API; it copies no CBC source files, models or textures.
