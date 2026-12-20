# M2: five range bands, and the capacity revision (M1) in 0.7.0-dev

> **Context:** a hobby Minecraft 1.20.1 (Fabric) addon for the Create Big Cannons mod. Everything here is game mechanics: in-game items, blocks, block units and tick timing. No real-world systems are modelled or referenced.

Written, partly unit-tested, **not compiled through Loom and not run in game**.

## Capacity (M1)

| Tier | Capacity | Probes per band | Recharge per probe |
| --- | --- | --- | --- |
| Mk I | 5 | 1 | 6.0 s |
| Mk II | 10 | 2 | 3.0 s |
| Mk III | 15 | 3 | 2.0 s |
| Mk IV | 20 | 4 | 1.5 s |
| Mk V | 25 | 5 | 1.2 s |
| Heaven's Fury (Mk VI) | 30 | 6 | 1.0 s |

Each tier adds one probe per band (+5 per tier with five bands). Heaven's Fury is a fully upgraded Mk V plus an
Ascension Core, crafted shapeless (R17), not bought. The in-flight probe limit per cannon is 30.

## Bands

Probe ranges are decided by physics, never by distorting it: the launch speed is the cannon's, gravity and drag are the
validated CBC model, nothing is boosted or removed.

1. Usable elevations are the cannon's own limits (`maximumElevation()` from the assembled cannon, capped at 60 degrees;
   only elevations of at least 1 degree are used, so depression is never planned).
2. The **envelope** runs from the level-ground range at the lowest usable elevation to the smaller of the cannon's greatest
   reachable range and 600 blocks. It is recomputed for the actual cannon and charge each salvo. (The 100 block minimum
   added on 2026-11-22 was removed again by patch 0021: the envelope starts where the 1 degree floor lets a shell land.)
3. The envelope is cut into **five equal bands**: Near, Short, Medium, Long, Extended. Because it is built from reachable
   angles, no band is unreachable (the illustrative 0 to 600 split would not be: a charge reaching 461 blocks cannot fill
   Extended). A stronger charge widens every band up to the 600 cap.
4. A band with k probes places them at the centres of k equal sub-intervals, then solves each launch elevation by bisection
   on the rising (low-angle) branch of the range curve. The high-angle branch is not used.
5. Capacity is always bands x probes-per-band; automatic distribution gives every band the same number. A partly recharged
   magazine spreads the remainder middle-first (Medium, Short, Long, Near, Extended).

Ranges are level-ground ranges (back to launch altitude). Real terrain shifts where a probe lands; finding that out is what
the probes are for.

Manual allocation is not implemented. `BandAllocation` already accepts any non-negative counts that fit the magazine
(25 in one band, 15 + 10, zeros), and the planner handles them (tested). Persisting a custom allocation with the Designator
is not built.

## High angle (for the achievements)

"High-angle" is defined by the physics of the specific cannon and charge: an elevation **above the elevation of maximum
range** (`Ballistics.peakRangeElevation`). Below that peak a range is reached by a flat trajectory; above it the same
ranges are reached again by a lofted one. It is about 45 degrees in a vacuum and lower with drag, so it differs per
projectile and charge. No achievement logic exists yet.

## What changed in the M1 code

- `DesignatorTier` (capacities, Mk VI, upgradable flag), `TierCosts` and the config writer skip non-upgradable tiers, the
  upgrade service refuses Mk VI.
- `ProbeSalvoManager.launchPlanned` (new): launches absolute elevations along the bore's horizontal heading, tagging each
  probe with its band. `launchSalvo` (the old +/-6 degree fan) is kept for the debug command.
- `ProbeSettings`: no mount cooldown, and results stay until that mount's next salvo.
- `SightService.requestProbe` plans and launches through the bands; the results panel draws one legend line per band.
- 0.7.0-devR1 adds the scrollable upgrade list (`ScrollModel`, unit-tested; the screen using it is Minecraft-facing and untested).
- Not yet done: the in-flight limit shown to the player, band edges on the HUD.

## Tested (no Minecraft needed)

Tier capacities, recharge times and per-band counts; cost rules including "Mk VI cannot be bought"; band allocation;
envelope limits (never below 1 degree, never above 60, respects a cannon limited to 30 or with a 10 degree minimum, capped at
600); every planned probe reaching its target range under the real force model to within 0.05 blocks; ordering;
all tiers filling all bands; custom allocations; unusable envelopes; vacuum peak at 45 degrees; absolute-elevation launches.

## Not tested

All Minecraft-facing code: the bridge's elevation limits (`PitchOrientedContraptionEntity.maximumElevation()/maximumDepression()`
exist in the 5.8.2 jar but were not exercised), the launch wiring, packets, the HUD legend, the Heaven's Fury recipe, item
glint and rarity, creative tab stacks, the ranges config and the chunk-based mount search.
