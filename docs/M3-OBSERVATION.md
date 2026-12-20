# M3: observation correctness, landing-sphere reconnaissance

> **Context:** a hobby Minecraft 1.20.1 (Fabric) addon for the Create Big Cannons mod. Everything here is game mechanics: in-game items, blocks, block units and tick timing. No real-world systems are modelled or referenced.

Milestone names follow the consolidated roadmap of 2026-11-10 (M1 capacity, M3 range bands, M3 observations, M4 HUD,
M5 cannon discovery, M6 and later Coordinator onwards). Earlier notes and the 0.6.1-devR2 drop called this work "M3";
that label is retired. The hook tag is `M3-HOOK`; the strip scripts (`tools/disable-m2.sh` / `tools/disable-m3.sh`)
named by earlier revisions were not kept in the repository.

Status: written, partly unit-tested, **not compiled through Loom and not run in game**.

## What M3 does

When a probe lands, scan a **10-block-radius sphere** centred on the landing point and record:
- surface blocks only (a solid block with at least one face-adjacent neighbour known to be open space);
- **median hardness** and **median blast resistance**, stored separately (plus CBC `block_armor` toughness and hardness
  medians, since those decide shell penetration);
- the **deduplicated list of encountered block types**, no counts, sorted alphabetically (assumption: the spec gave no order);
- how much of the sphere was **unknown** (unloaded chunk or outside the height limit), which is never treated as open or empty.

Observations belong to their cannon (mount key) and probe. A new salvo no longer deletes a cannon's observations:
they live until their 5 minute expiry (changed from the original rule in 0.7.0-devR13; see REVISIONS). Observations are separate
from the probe simulation and are not persisted.

## Status by layer

| Layer | Files | Code written | Unit-tested | Minecraft-facing compile | Runtime | CBC integration |
| --- | --- | --- | --- | --- | --- | --- |
| Pure core | `recon/*.java` | yes | **yes** (`ReconSelfTest`) | n/a (no Minecraft) | n/a | n/a |
| Minecraft layer | `recon/mc/*.java` | yes | no | **no** | **no** | **no** |
| Hooks in M1 files | 3 lines tagged `M3-HOOK` | yes | no | no | no | no |
| Accessor in M1 sim | `ProbeSalvoManager.mountKeys()` | yes | yes (via tracker test) | n/a | n/a | n/a |

Unit tests cover: sphere geometry (4,169 blocks for a block-centred radius-10 sphere, brute-force comparison at
fractional and negative centres, inclusive boundary at exactly 10, nudge cases, central symmetry, each block visited
once); the surface rule (enclosed mass, open space, exposure from outside the sphere, unknown neighbours never open);
a flat-ground reference count; deduplication and separate medians; unbreakable blocks excluded from the hardness
median; unknown space; the store lifecycle (per-cannon isolation, salvo clearing, expiry, live/stale boundaries); the
landing tracker against a real `ProbeSalvoManager`; and the `M` prefix for negative coordinates.

## Isolation

- M3 is **off by default**: the `recon` section of `config/artillery_optics/artillery_optics.json` defaults to
  `"enabled": false`. With it off, M3 does no work and a first build behaves like 0.6.1-dev.
  `/artilleryoptics recon on|off|status|reload` toggles it per session.
- All M3 code is in `recon/` (pure) and `recon/mc/`. M1 files contain exactly three tagged lines (plus their imports):
  `ArtilleryOptics.onInitialize`, `ArtilleryOpticsClient.onInitializeClient`, `ArtilleryOpticsHud.render`. The command is
  registered by M3 itself, so `ArtilleryOpticsCommand` is untouched.
- Not touched: tiers, upgrades, magazine, recharge, salvo launch, results panel, networking of M1.
- The strip scripts (`tools/disable-m2.sh`) that deleted the recon packages and every `M3-HOOK` line were not kept in the
  repository; isolation today is the `recon` config switch alone. `ProbeSalvoManager.mountKeys()` remains (read-only).
- The preserved M1 snapshot is `artillery-optics-0.6.1-dev-source.zip` with `setup-artillery-optics-0.6.1-dev.sh`.

## Assumptions about M1 interfaces

M3 depends on these exact M1 members. If a first build or a later M1 change alters any of them, M3 is what to fix:

1. `ProbeRuntime.manager(ServerWorld)` returns the world's `ProbeSalvoManager`.
2. `ProbeSalvoManager`: `mountKeys()` (new), `salvo(key)` returning `SalvoInfo` with `salvoId()`, `probes(key)`.
3. `ProbeFlight`: `id()`, `status()` with `Status.IMPACTED`, and `position()` being the impact point once landed.
4. A probe belongs to its cannon's current salvo. If a cannon launches while older probes still fly, they are attributed to
   the newer salvo id.
5. `CbcBridge.mountKey(ServerWorld, BlockPos)` produces the same key the manager uses.
6. `SightLink.held(player)` and `SightLink.read(stack)` (dimension and mount position) identify which cannon a holder sees.
7. The probe magazine and salvo size play no part: M3 only reacts to probes that land.
8. Time is world ticks (`server.getOverworld().getTime()`), not real time.

## Open items

- **Lifetime (decided, later revised).** LIVE for 30 s after landing, then STALE; removed after 5 minutes. A new salvo
  no longer removes them (changed in 0.7.0-devR13; see REVISIONS). Constants: `ReconStore.LIVE_TICKS` and `REMOVE_TICKS`.
- **Old ray-fan terrain columns (decided: replace; done).** The sphere data replaced the fan columns in the results side
  view and the Y slice; only the `/artilleryoptics probe fan` debug command still fires the old fan.

## Likely to need changes after the first real build

- `McWorldView`: Yarn names (`isOutOfHeightLimit`, `ChunkManager.isChunkLoaded(int,int)`, `getCollisionShape`,
  `getHardness`) and the CBC armor provider call (`getProperties(BlockState)`, `toughness/hardness(World, state, pos, true)`;
  the final boolean is copied from CBC's own call and was not decoded).
- "Solid" is defined as a non-empty collision shape. Snow layers, slabs and similar partial blocks are treated as solid, and
  water, plants and air as open. This is an assumption, and it determines what counts as "surface".
- `ReconHud` layout (top-left under the top bar) and text volume at small GUI scales.
- Scan cost: about 4,200 positions plus neighbours per landing; capped at 2 scans per tick. Not measured.
- `ReconService.tick` creates an (empty) probe manager for every world it visits.

## Not done (updated 2026-12-12)

Done since this document: radar and Y-slice rendering, hatching of unobserved terrain, replacing the ray fan in the
results view, per-band probes. Still not done: persisting observations across restarts (deliberately short-term,
`ReconStore`).
