# R27: reference load, Coordinator rotation, overlay layout

> **Context:** a hobby Minecraft 1.20.1 (Fabric) addon for the Create Big Cannons mod. Everything here is game mechanics: in-game items, blocks, block units and tick timing. No real-world systems are modelled or referenced.

Written, partly unit-tested, **not compiled through Loom and not run in game**.

## 1. Reference load (probes and solver independent of the propellant)
Before: probes, the solver, the sight's ranges and the reach all came from `CbcBridge.snapshot`, which walks the barrel like `fireShot()` and needs a loaded breech, shell and charge. An empty cannon showed nothing and a different charge changed every band.
Now: `CbcBridge.reference` uses the real muzzle and bore, but
- launch speed = min(barrel cells minus `shell_blocks`, CBC's max safe charges) x `power_per_charge`, or `speed_override` when above zero;
- the shell is `reference.json` `shell` (default `createbigcannons:he_shell`), created unspawned so CBC's own drag and gravity data apply.
Config `config/artillery_optics/reference.json`: `shell`, `shell_blocks` (2), `power_per_charge` (2.0), `speed_override` (0).
**These defaults are assumptions.** Use `/artilleryoptics reference` at a cannon: it prints the reference speed and, if something is loaded, the real speed, so `power_per_charge` or `speed_override` can be set to match. The shell id `createbigcannons:he_shell` is from memory, not verified.
Still uses the loaded shot: oracle, validator, snapshot and bench commands, and the Coordinator's OPERATIONAL state (ready to fire).
Not done: showing the loaded charge on the HUD next to the reference (not decided), a per-cannon override.

## 2. Coordinator rotating cannons
Overrides the earlier rule that the Coordinator never aims cannons; switchable in `config/artillery_optics/rotation.json`: `mode` (`RATE_LIMITED` or `OFF`), `yaw_degrees_per_second` and `pitch_degrees_per_second` (10), `require_kinetic_power` (false).
Commands (Coordinator in hand; owner, authorization list or operator, same as registration, which is my assumption): `/artilleryoptics coordinator aim <number> <x> <y> <z> [high]`, `aim status`, `aim stop <number>`. The target y is the height of the point to hit (top face of a block).
How: each tick the mount's stored yaw and pitch are nudged toward the solved bearing and elevation, capped at the configured speeds, elevation inside the cannon's own limits. It re-solves every 5 ticks because the muzzle moves as the barrel turns. It solves against the reference load. The direction of CBC's angles is learned on the first moves (1 degree steps), so no sign convention is assumed. It stops in position (within 0.05 degrees), or when the cannon unloads or is disassembled, or when the mount does not respond for 2 s.
**Unverified:** the mount's angle members were not inspected. `MountAimer` looks for `getYaw/getPitch/setYaw/setPitch` on `CannonMountBlockEntity`, else float fields `cannonYaw/cannonPitch`, and logs what it found (`[rotation] mount angle access: ...`). If nothing is found rotation refuses. If it writes but the barrel does not move, CBC's stored angle does not drive the contraption on its own; paste the decompiled `CannonMountBlockEntity` and `PitchOrientedContraptionEntity` and I will use the real path.
Never fires; never touches the loaded contents. Remote fire authorization is still undecided.
Not built: an overlay or map control for it, orders from a volley (M12), a visible "turning" state on the map.

## 3. Overlay layout
The vanilla hotbar is hidden while the overlay is open (`InGameHudMixin`, `require = 0`, so a wrong method name does nothing rather than crash), and the TARGET panel sits at the bottom centre under the scope circle, as wide as the circle so it cannot reach the slice panel. The header carries the id, ESTIMATED and the key.

## Manual checklist
1. Build; the log shows `[rotation] mount angle access: ...` the first time rotation is used. 2. Empty cannon: hold the Designator: top bar shows REF CHG, REACH and LVL RNG; the probe key launches a salvo. 3. `/artilleryoptics reference` at a loaded and an empty cannon. 4. Overlay open: no hotbar; press the target key at a block: panel at the bottom. 5. Register the cannon, hold the Coordinator, `coordinator aim 1 <x> <y> <z>`: the barrel turns, message "in position". 6. `aim stop 1`. 7. `rotation.json` mode OFF, restart: refused.
