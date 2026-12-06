# M7: Coordinator map (0.7.0-devR21)

> **Context:** a hobby Minecraft 1.20.1 (Fabric) addon for the Create Big Cannons mod. Everything here is game mechanics: in-game items, blocks, block units and tick timing. No real-world systems are modelled or referenced.

Written, partly unit-tested, **not compiled through Loom and not run in game**. The screen is the least verifiable part of the project so far: expect layout and drawing fixes in the first debug session.

## Decisions made while implementing (confirm or change)
1. The map shows one dimension: the one the player is in. Cannons in other dimensions are not listed on it.
2. Only layers with data exist: terrain, cannons (with state), bearings, ranges. Predicted impacts, selected targets, proposed trajectories and Spotter positions come with the features that produce them.
3. Opening the map is a plain use of the Coordinator. Registration is still sneak + use with a linked Designator in the other hand (or the commands); the ADD screen and the searchable list are not built.
4. Refresh: the screen asks the server every 5 s. Each refresh re-verifies every registered cannon (a CBC snapshot per loaded cannon), so a very large battery would cost a lot; the bench command measures that cost per cannon. Cap the refresh rate or move to events if it shows up.
5. Certainty: CONFIRMED (Spotter) uses the same 30 s window as LIVE (probe). Predictions are ESTIMATED (no layer shows any yet).
6. Packet budget: at most 256 cells and 120,000 column pairs per refresh; the least recently touched cells are left out first.
7. Never-observed terrain is blank; observed-but-unreadable columns are hatched; nothing is interpolated.
8. Reach on the map is the band planner's envelope maximum (charge limited, ground aware), the same number as REACH on the top bar.

## Manual checklist
1. Use the Coordinator: the map opens, titled with its id. 2. With a registered cannon: its marker appears; select it: identity, state, bearing, reach and grid in the side panel. 3. Toggle each layer: it appears and disappears alone. 4. recon on, fire a salvo at a registered cannon: terrain cells appear within 5 s with LIVE, then STALE after 30 s. 5. Drag, scroll around the cursor (the point under it stays), FIT. 6. Unload the cannon's chunk (walk away): its marker becomes a dot flagged stale with its last known state. 7. Disassemble it: X marker, INVALID. 8. Escape closes.
