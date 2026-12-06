# M6: Coordinator (0.7.0-devR19)

> **Context:** a hobby Minecraft 1.20.1 (Fabric) addon for the Create Big Cannons mod. Everything here is game mechanics: in-game items, blocks, block units and tick timing. No real-world systems are modelled or referenced.

Written, partly unit-tested, **not compiled through Loom and not run in game**.

## What exists
Registry rules (unit-tested), persistence, item id and copy detection, registration of a Designator's cannon, state verification, authorization, an interim command and item interface.

## Decisions made while implementing (confirm or change)
1. Uniqueness is per Coordinator: the same cannon identity can be registered with two different Coordinators. The roadmap says "one Designator per cannon and one cannon per Designator" without saying whether that is global.
2. Interim interface instead of the registration screen: sneak + use with the Coordinator and a linked Designator in the other hand, and the commands. The insert slot + ADD screen and the searchable list are not built.
3. A Designator must be linked to the cannon's current generation (CURRENT). Stale links and links made before R18 are refused with a message telling you to link again.
4. The authorization list (not only the owner) may use the Coordinator and edit registrations; only the owner or an operator grants or revokes. Operator = permission level 2.
5. An NBT copy is reissued as a new, empty Coordinator owned by whoever uses it; it does not keep map access (there is no map yet).
6. Ids are sequential C1, C2, ... and never reused.
7. An unloaded cannon keeps its last known state and is listed as UNAVAILABLE now, last known, STALE.

## Manual checklist
1. Craft or give a Coordinator; use it: action bar shows `C1: 0 cannon(s)`. 2. Link a Designator to an assembled cannon, hold both, sneak + use: `Registered ...`. 3. Again: `already registered`. 4. `/artilleryoptics coordinator list`: OPERATIONAL when the cannon is loaded and ready. 5. Disassemble the cannon, wait a few seconds, list: INVALID. 6. Reassemble, link again, register: replaces the invalid entry. 7. Duplicate the Coordinator in creative: the first one used stays authoritative; the other says it was reissued. 8. `authorize` and `revoke` with a second player: only the owner can. 9. Restart: registrations and authorizations persist.
