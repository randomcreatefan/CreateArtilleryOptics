# M11: punch cards (0.7.0-devR26)

> **Context:** a hobby Minecraft 1.20.1 (Fabric) addon for the Create Big Cannons mod. Everything here is game mechanics: in-game items, blocks, block units and tick timing. No real-world systems are modelled or referenced.

Written and unit-tested (pure core and file handling), **not compiled through Loom and not run in game**. R28 adds the Minecraft layer (item, commands, Coordinator use); there is still no screen.

## What exists
`punchcard/`: `PunchCard` (the record and its validation), `Json` (a strict reader and writer, no dependency), `PunchCardCodec` (card to JSON and back, always revalidating), `PunchCardFiles` (a folder of cards). Tests: `PunchCardSelfTest`.

## Rules from the roadmap
- Cards are optional; nothing requires one.
- A card is a record. It carries no player, owner or permission, so loading one grants nothing. Use still goes through Coordinator authorization, and every cannon is re-verified at use time (M12).
- Revalidated on load: a card that does not parse, has a wrong type anywhere, or fails validation is refused with every reason.
- JSON export, "like a Create schematic" in spirit: plain files in a folder.

## Decisions made while implementing (confirm or change)
1. **Contents.** The roadmap never says what a card holds. I read it as a saved volley plan: for each entry a cannon identity (structured fields, the real key; the text label is written for humans and never read back), a target point, and LOW or HIGH elevation; plus a timing mode (SIMULTANEOUS_FIRE or SYNCHRONIZED_IMPACT). If a card should hold something else (a single target, a battery group, a Coordinator map view), this is the part to redo.
2. **One entry per cannon mount** (even if the generation differs), because a volley never orders two firings from one cannon.
3. **Limits:** 256 entries, 48-character name, coordinates within 30,000,000. The 256 is my own number.
4. **Schema version 1.** A different version is refused, not guessed at.
5. **Location:** `config/artillery_optics/punch_cards/`, one `.json` per card, as the roadmap's "relevant folder, else the config folder" (the Minecraft layer will pass the path; nothing writes there yet).
6. **Saving never overwrites** (`-2`, `-3` appended). **Loading accepts only a plain file name** (letters, digits, `_`, `-`, 48 characters, `.json`), so a name cannot reach outside the folder, and refuses files over 1 MB.
7. Unknown extra fields in a file are ignored; wrong types are refused.
8. Not stored: who made it, a Coordinator id, a world. A card is portable between worlds; whether its cannons exist there is a use-time check.

## R28: item and use (uncompiled, not run in game)
- **Item** `artillery_optics:punch_card` (stack of 1, creative tab, placeholder paper sprite). It stores the card's JSON in its NBT ("Card"), revalidated on every read; an item card holds at most 64 entries (NBT string limit), bigger plans stay files.
- **Use:** with a Coordinator in the other hand, use turns every registered cannon on the card to its target (no firing); sneak + use records the Coordinator's current aim orders onto the card (timing SIMULTANEOUS_FIRE). Without a Coordinator, use shows the card summary.
- **Commands** (`/artilleryoptics coordinator card ...`): `list` (files in config/artillery_optics/punch_cards), `import <file>` (file onto the held card), `export` (held card to a file, never overwrites), `fire confirm` (card in one hand and Coordinator in the other: a volley with the card's timing).
- **Rules kept:** a card grants nothing; the player must be authorized on the Coordinator, each cannon must be registered on it with the same generation (a rebuilt cannon is skipped and reported), and every order goes through the normal rotation checks. Skipped entries are listed.
- **Timing (patch 0020):** `fire confirm` hands the cannons to `VolleyService` with the card's timing (see docs/REVISIONS.md). Aim-only use is unchanged and ignores timing.
- **No crafting recipe yet:** the roadmap gives none, and recipes are not to be invented silently. The card is creative-menu only until you give one.
- **Not built:** a screen for cards, the paper look, a Coordinator tab, volleys (M12).

## Manual checklist
Nothing to check in game yet. Build, and run `sh tools/run-core-tests.sh` (it now includes `Punch cards`).
