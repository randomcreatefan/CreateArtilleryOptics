# M9: intelligence history (0.7.0-devR20)

> **Context:** a hobby Minecraft 1.20.1 (Fabric) addon for the Create Big Cannons mod. Everything here is game mechanics: in-game items, blocks, block units and tick timing. No real-world systems are modelled or referenced.

Written, partly unit-tested, **not compiled through Loom and not run in game**.

## Decisions made while implementing (confirm or change)
1. Version key: fixed 100 x 100 block world cells (the roadmap's grid reference size). A sphere that straddles cells is split, so one observation can version up to four cells.
2. Retention: the roadmap says "200 observations and 5 versions each per Coordinator". Read as 200 cells with 5 versions each; the least recently touched cell is dropped first.
3. No "contradiction". The server reads ground truth, so two readings that differ are a change over time: reported as "changed since" with both timestamps. Only a changed version whose provenance differs from its predecessor's is flagged DISCREPANCY. This is Claude's roadmap proposal (items 6 and 7 of the outstanding decisions); it was never explicitly answered.
4. "Confidence" is not implemented (no Spotter yet; the roadmap proposed coverage fraction).
5. Only terrain columns are versioned (what the radar and slice draw). Block type lists and median hardness values of observations are not kept in history.
6. Only probe observations feed it for now, only for Coordinators that have the cannon registered with a valid identity, and only while recon is enabled. Spotters (M8) will use the same entry.
7. Observations are merged in arrival order; there is no reordering by tick.

## Manual checklist
1. recon on; register a cannon with a Coordinator (R19). 2. Fire a banded salvo; log shows `[history] C1 cell (x, z): NEW_CELL v1`. 3. Fire again at the same terrain: CORROBORATED or NEW_VERSION with refined columns. 4. `/artilleryoptics coordinator history` lists cells; `history <cellX> <cellZ>` lists versions; with two more numbers it compares. 5. Break terrain under an earlier landing, fire again: a version with changed columns. 6. Restart: history persists.
