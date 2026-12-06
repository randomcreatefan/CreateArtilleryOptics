# M8: Spotter (0.7.0-devR22)

> **Context:** a hobby Minecraft 1.20.1 (Fabric) addon for the Create Big Cannons mod. Everything here is game mechanics: in-game items, blocks, block units and tick timing. No real-world systems are modelled or referenced.

Written, partly unit-tested, **not compiled through Loom and not run in game**.

## Decisions made while implementing (confirm or change)
1. The scan is centred on the player's position, radius 25 blocks, run once on the server thread (about 65,000 block reads plus neighbours, behind a 5 s cooldown). Not measured.
2. Anyone holding a bound Spotter may activate it; only a player authorized on the Coordinator may bind or rebind it. Observations go only to the bound Coordinator, in the player's dimension, with no distance limit and no reachability check.
3. The binding lives in the Coordinator registry, the Spotter id on the item (8 hex characters, issued on first use). An NBT copy is therefore the same Spotter: same binding, shared cooldown.
4. "200 observations and 5 versions each per Coordinator" is read in two parts: the Spotter observation log keeps 200 observations (SpotterLog), and each history cell keeps 5 versions. The separate cap of 200 history cells (M9) is still my own choice.
5. Confidence is the coverage of the sphere (fraction of blocks that were loaded and read), the roadmap's proposal; it is stored with the observation, not yet shown on the map.
6. Markers expire after 60 real minutes (wall clock): downtime counts, a changed system clock shifts it. Clearing a marker never deletes its observation or the intelligence.
7. The recon tool list of the Coordinator is the `spotters` command for now; the registration screen with the insert slot and the recon tab is not built. The manual report form and a configurable radius are not built.

## Manual checklist
1. Craft or give a Spotter; use it unbound: "not bound". 2. Sneak + use with a Coordinator in the other hand: bound; `coordinator spotters` lists it. 3. Use it in the open: scan message with surface count and coverage; the map shows a CONFIRMED cell and a triangle marker. 4. Use again within 5 s: cooling down. 5. Rebind to a second Coordinator: the first no longer lists it. 6. `markers`, `markers clear 1`, `observations`. 7. Scan, change terrain, scan again: a new version for the changed cells; if a probe made the previous version, DISCREPANCY. 8. Restart: bindings, markers and observations persist.
