# M5: cannon discovery and identity (0.7.0-devR18)

> **Context:** a hobby Minecraft 1.20.1 (Fabric) addon for the Create Big Cannons mod. Everything here is game mechanics: in-game items, blocks, block units and tick timing. No real-world systems are modelled or referenced.

Written, partly unit-tested, **not compiled through Loom and not run in game**.

## Rules (from the roadmap decisions)
- Identity = dimension + mount position + generation. Text form `OVERWORLD-M120-64-30-G3`; structured fields are the real key.
- First assembled cannon at a mount is G1. Yaw and pitch changes keep the identity.
- Disassembly invalidates the identity; assembling again gives the next generation, never reusing an old one. Invalid is sticky.
- Unloaded terrain is never read; the last known state is kept.

## Decisions made while implementing (confirm or change)
1. Disassembly is confirmed after 3 consecutive once-a-second checks finding no cannon (IdentityTracker.MISSES_REQUIRED). Reason: a contraption entity can be missing for a moment when a chunk or world loads. Assembly is immediate.
2. Discovery is event-driven (mount block entities that load), not a chunk scan around players, so it costs nothing per tick for chunks without mounts. It does not use artillery_link_range.
3. A Designator link stores the generation at link time; a stale link still works.
4. Drop mortars count as assembled cannons here (CbcBridge.isAssembledBigCannon only checks the contraption type); the sight and probes still reject them.

## Manual checklist
1. Build; log shows the version. 2. Assemble a cannon: log `[identity] cannon assembled: ...-G1`. 3. Rotate it: no new line. 4. `/artilleryoptics identity` looking at the mount prints the identity. 5. Disassemble: after about 3 s `identity invalidated`; `identity list` shows INVALID. 6. Reassemble: G2. 7. Link a Designator before and after: `identity link` shows CURRENT, then STALE after a reassembly. 8. Restart the world: `identity list` unchanged, no generation burned.
