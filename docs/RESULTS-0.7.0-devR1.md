# In-game results for 0.7.0-devR1 (reported 2026-11-14)

> **Context:** a hobby Minecraft 1.20.1 (Fabric) addon for the Create Big Cannons mod. Everything here is game mechanics: in-game items, blocks, block units and tick timing. No real-world systems are modelled or referenced.

Build: `BUILD SUCCESSFUL` with Loom 1.7.4 on the first attempt (the observation layer, bands, Heaven's Fury, ranges config
and the scrolling upgrade screen all compiled). The only compiler note is the existing deprecated-API note in
`SightService`. The mod loaded as `artillery_optics 0.7.0-devR1` with no errors in the startup log.
`tools/run-core-tests.sh` failed on the author's machine because it word-split a path containing spaces; fixed in R2.

## Verified at runtime (from the log)

| What | Evidence |
| --- | --- |
| Banded launch | `salvo #1 launched ... 30 banded probes`; elevations +1.2 to +27.0 degrees, all 30 landed |
| Magazine recharge, Heaven's Fury | 43 s after a full salvo: 30 probes; 12 s later: 12 probes; 8 s later: 8 probes; 49 s later: 30 (capped). That is exactly 1 probe per second and a 30 s refill |
| Partial magazine bands | 12 probes and 8 probes planned and launched across the bands |
| Replacement | each new salvo logged "N previous result(s) replaced" |
| Cannon elevation limits | `/artilleryoptics snapshot`: limits -30.0 to 60.0 degrees, read through `maximumDepression()` / `maximumElevation()` |
| Chunk-based mount search | commands found the mount without "No cannon mount found" |
| Command branch merge | `/artilleryoptics recon status` answered: the separately registered M3 branch merged into the root |
| Force-model oracle | 60 states, max error 1.388e-17 b/t^2 |
| Free-flight replay at 60 degrees | 211 ticks recorded, exact match for 210, deviation at tick 210 = impact one tick before removal; shell 7.848 b/t |
| Benchmark | snapshot 9.6 us, range table 42.8 us per cannon; 150 cannons = 7.86 ms (15.7% of a tick) |
| ACTIVE_LIMIT | not hit |

## Not yet confirmed

- Whether the M3 sphere observations were created and displayed: recon was switched on after one salvo and the log has no
  scan errors, but the log cannot show the readout. Needs a screenshot.
- Heaven's Fury recipe, glint, rarity, creative-menu entries, upgrade screen scrolling, `ranges.json` contents.

## Findings

1. **Level range is not landing range.** The cannon's muzzle was at y 177.2 and the ground around y 167 (about 10 blocks
   lower). The planner assumes the probe lands at launch altitude, so the Near band, planned for roughly 44 to 137 blocks,
   landed at 125 to 175 blocks. All 30 probes landed between 125 and 558 blocks against an intended 44 to 505. Several
   low probes hit the same terrain step at about 174 blocks. Options are in the reply that accompanied this file.
2. **The legacy fan breaks the 60 degree rule.** The debug command's fan around a 60 degree bore launched probes at +63 and
   +66 degrees. It is not used by the Designator, but it ignores the cannon's limit.
3. **Range table cost.** It is 42.8 of the 52.4 microseconds per cannon, and it depends only on the profile and the launch
   speed, so it can be cached per cannon until either changes.
4. The 4,807 "observations" reported by the status command are the old ray-fan counts, not M3 spheres.
