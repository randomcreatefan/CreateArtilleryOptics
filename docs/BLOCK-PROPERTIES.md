# Block properties relevant to reconnaissance (CBC 5.8.2, Minecraft 1.20.1)

> **Context:** a hobby Minecraft 1.20.1 (Fabric) addon for the Create Big Cannons mod. Everything here is game mechanics: in-game items, blocks, block units and tick timing. No real-world systems are modelled or referenced.

Investigated from the decompiled `createbigcannons-5.8.2-mc.1.20.1-fabric.jar`. Names that look alike are not
interchangeable: the four values below come from two different systems.

| # | Value | Source and API | What it means | Use for recon |
| --- | --- | --- | --- | --- |
| 1 | CBC **toughness** | `BlockArmorPropertiesHandler.getProperties(state).toughness(level, state, pos, boolean)`; datapack `data/*/block_armor/*.json` (`"toughness"`) | Compared with the projectile's momentum (`mass * incident velocity * bonus`). `toughnessPenalty = toughness - momentum`; the block is broken through when that is below 0.01 and the block is not unbreakable. Also scales durability loss. | Yes: how hard a block is for a shell to punch through. |
| 2 | CBC **hardness** | same provider, `hardness(level, state, pos, boolean)`; datapack key `"hardness"` | Compared with the projectile's `penetration`. `hardnessPenalty = hardness - penetration` drives bounce chance and shatter (shatters when the penalty exceeds the projectile's own toughness). | Yes: whether a shell will bounce or shatter on it. |
| 3 | Vanilla **hardness** (destroy time) | `BlockState.getHardness(world, pos)`; -1 means unbreakable | How long a block takes a player to mine. | Marginal. Useful mainly to flag unbreakable blocks (-1). Must not be averaged into a median as if it were a number. |
| 4 | Vanilla **blast resistance** | `Block.getBlastResistance()` | How well a block resists explosions. | Likely relevant to how much an HE burst can destroy. Whether CBC's explosion code reads this exact value was not verified. |

Notes
- CBC's values (1, 2) are server datapack data, synced to clients by `BlockArmorPropertiesHandler.syncTo`, so a
  client can read them too. A block with no entry gets CBC's default provider; read through the handler, never by parsing
  JSON.
- The provider takes a world, state and position, so a value can depend on the block entity (for example mimicking or
  copycat blocks report the block they imitate). The extra boolean argument was not decoded; call it with `true`
  exactly like the projectile does.
- Observation reports keep the four values separate: median of each over the observed surface, with unbreakable
  blocks counted and shown apart from the medians.
- Recommended display order for artillery use: toughness, hardness (what shells care about), then blast resistance,
  then vanilla hardness as a secondary line.
- Decision for the project owner: include all four (recommended), or only the vanilla pair named in the original plan.
