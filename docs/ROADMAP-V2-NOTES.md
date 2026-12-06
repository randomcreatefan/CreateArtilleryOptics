# Notes on the consolidated roadmap of 2026-11-10 (handover baseline 0.6.1-dev)

> **Context:** a hobby Minecraft 1.20.1 (Fabric) addon for the Create Big Cannons mod. Everything here is game mechanics: in-game items, blocks, block units and tick timing. No real-world systems are modelled or referenced.

Milestone names follow that roadmap: M1 capacity, M2 range bands, M3 observations, M4 HUD, M5 cannon discovery, M6 and
later Coordinator, Spotter, history, firing solutions, punch cards, volleys, manual, achievements. The earlier labels
("M2" for the landing sphere) are retired.

## Decisions received (all binding)

- Observations: LIVE for 30 s after landing, then STALE; removed after 5 minutes or at that cannon's next salvo.
- The probe results panel stays until the next salvo (no timed expiry).
- Probe limit 30. One probe per band per tier level (+5 per tier). Bands must only use elevations the cannon can reach and
  may be redesigned so that capacity is always bands x probes-per-band. Heaven's Fury (Mk VI) = Mk V + nether star
  (provisional recipe, shapeless), 30 probes, enchantment glint, highest rarity (epic name colour); compat code for hiding
  recipes is acceptable (not done); recipes proper arrive in a separate brief.
- **Permanent:** artillery solutions use the project's own validated ballistic implementation, not a new solver and not
  CBC's code. Any delta that says otherwise is to be ignored on that point unless Gabe says so.
- Sight: a reticle disc only, with the rest of the HUD kept readable (M4, not built).
- Old ray-fan terrain columns are to be replaced by the sphere data (not done).
- Yaw and pitch are what "movement" of a cannon means for identity; the debug command's mount search radius now equals the
  link range. Two separately configurable ranges (links and artillery links), both defaulting to Create's 256.
- Achievement 13: facing south within 3 degrees either side of due south. Achievement 16: reopen within 1 second.
- High angle: calculated by the project (see M2-BANDS.md).
- Recipes arrive in a separate brief; for now the items are in the creative menu. Intermediate components still to be
  implemented (which ones is not yet known).

## Status by feature (roadmap rule: report each layer separately)

Updated after the 0.7.0-devR1 test; details in `docs/RESULTS-0.7.0-devR1.md`. "Compiled" means compiled through Loom by the
author (0.7.0-devR1). Items added after that (column grid, terrain map, cannon identity, scroll model use) are written and
unit-tested only.

| Feature | Written | Unit-tested | Compiled | Runtime-tested | CBC-integration-tested |
| --- | --- | --- | --- | --- | --- |
| Tiers 5/10/15/20/25, Mk VI, costs | yes | yes | yes | magazine yes (Mk VI timing); costs and upgrade screen no | n/a |
| Probe magazine recharge | yes | yes | yes | **yes** (1 probe/s at Mk VI, 30 s refill) | n/a |
| Band planner and banded launch | yes | yes | yes | **yes** (30, 12 and 8 probe salvos) | yes (CBC elevation limits read) |
| Cannon elevation limits | yes | no | yes | **yes** (-30 to 60) | yes |
| Observation sphere core | yes | yes | n/a | no | n/a |
| Observation Minecraft layer (off by default) | yes | no | yes | enabled, readout unconfirmed | no |
| Column grid and terrain map (radar and slice data) | yes | yes | no | no | no |
| Cannon identity generations (M5 bookkeeping) | yes | yes | no | no | no |
| Ranges config, chunk mount search | yes | no | yes | mount search yes; config file unconfirmed | n/a |
| Heaven's Fury recipe, glint, rarity, creative items | yes | no | yes | unconfirmed | n/a |
| Scrollable upgrade list | yes | scroll logic yes | yes | unconfirmed | n/a |
| Force-model oracle and replay | yes | n/a | yes | **yes** (oracle 1.4e-17; replay exact for 210 ticks at 60 degrees) | **yes** |
| Coordinator, Spotter | placeholder items only | no | yes | no | n/a |
| Everything in M4 onward | no | no | no | no | no |

## Still open

- Which intermediate components are needed for the recipes (names and uses).
- Whether the Mk VI should appear in the upgrade menu at all (currently it does not; it is crafted).
- Upgrade list scrolling is in 0.7.0-devR1 (logic tested, screen untested). Manual band allocation and the rest of M4 are not built.
- Exact boundaries are now computed, not fixed, so the roadmap's illustrative 0-600 split no longer applies.
