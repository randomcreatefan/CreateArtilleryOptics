# Recipes delta (pasted by Gabe, 2026-11-22; the delta is not complete)

> **Context:** a hobby Minecraft 1.20.1 (Fabric) addon for the Create Big Cannons mod. Everything here is game mechanics: in-game items, blocks, block units and tick timing. No real-world systems are modelled or referenced.

Status rule from the record itself: the manufacturing route is approved. The three intermediate-component ingredient lists are
PROPOSALS, not approved recipes, and the exact assembly sequences were never finalised. Do not silently change ingredients,
quantities, components or manufacturing methods.

Decisions after the first reading (Gabe, 2026-11-22):
- Precision Mechanisms are cheap for him to mass produce, so their 80% assembly success is not a design concern.
- Mechanical Crafting layouts must be ONE CONNECTED GROUP with FEW EMPTY SLOTS. A layout's size is its bounding box and is reduced
  as needed; 5x5 was meant for the non-intermediate tools, and a size is not a fixed requirement.
- Approved as proposed: the three sequenced assemblies (deploy and press steps only, no failure chance), the Designator Mk I 5x5 layout,
  the Ascension Core layout. NOT approved: the old Coordinator 5x5 and the old Spotter 4x4 layouts, redesigned in R17 (below) and
  waiting for approval.

What the code does with it (R17):
- Implemented: the cumulative upgrade cost table (default tier_costs.json); Heaven's Fury = fully upgraded Mk V Designator + Ascension Core
  (shapeless); the three sequenced assembly recipes with their transitional items; Mechanical Crafting recipes for the Designator
  Mk I (5x5, 15 of 25 filled), the Ascension Core (3x3, 7 of 9) and, as PROPOSALS awaiting approval, the Coordinator (3x3, 7 of 9) and the
  Spotter (3 rows by 2 columns, 5 of 6). tools/check-recipes.py checks every recipe against the recorded counts, connectivity and size.
- Layouts (O optical, V surveying, C control, K brass casing, B brass sheet, T electron tube, R redstone, M map, S sturdy sheet, N nether star):
  Designator: RBOBR / .KVK. / .TCT. / .B.B. / .R.R.     Ascension Core: .S. / SNS / OVC
  Coordinator: RCR / TMK / .V.                          Spotter (copper casing, compass): OC / MS / K.
- Still open: the Ascension Core's exact quantity of Sturdy Sheets (3 in the layout) is the one number to confirm.

---

# Artillery Optics — Intermediate Components and Crafting

## 1. Manufacturing system

Artillery Optics uses Create manufacturing machinery for its intermediate components.

### Intermediate components
- Manufactured using Create assembly-line processes.
- Use Deployers and related machinery, following the general approach of Precision Mechanism production.
- Exact assembly sequences have not yet been designed.

### Final tools
- Designator Mk I: Mechanical Crafting.
- Coordinator: Mechanical Crafting.
- Spotter: Mechanical Crafting.
- Designator Mk II–V: Inventory-based material upgrades through the existing upgrade UI.
- Heaven's Fury (Mk VI): Ascension Core transformation recipe.

The Coordinator does not require a Designator to craft. A valid bound Designator is required when registering a cannon with the Coordinator.

---

## 2. Intermediate components

The following ingredient lists were proposed. Their exact quantities and assembly sequences have not yet been formally approved.

### Optical Assembly

Proposed ingredients:
- Glass Pane ×2
- Amethyst Shard ×1
- Brass Sheet ×1
- Copper Sheet ×1

Manufacturing method:
- Create assembly-line manufacturing.
- Deployers and related machinery.
- Exact sequence not yet specified.

### Surveying Mechanism

Proposed ingredients:
- Precision Mechanism ×1
- Electron Tube ×1
- Brass Sheet ×2
- Redstone ×1

Manufacturing method:
- Create assembly-line manufacturing.
- Deployers and related machinery.
- Exact sequence not yet specified.

### Control Assembly

Proposed ingredients:
- Precision Mechanism ×1
- Electron Tube ×2
- Brass Casing ×1
- Redstone ×2

Manufacturing method:
- Create assembly-line manufacturing.
- Deployers and related machinery.
- Exact sequence not yet specified.

---

## 3. Final tool ingredient proposals

These are the recorded ingredient quantities for the final tools.

### Designator Mk I

- Optical Assembly ×1
- Surveying Mechanism ×1
- Control Assembly ×1
- Brass Casing ×2
- Brass Sheet ×4
- Electron Tube ×2
- Redstone ×4

Manufacturing: Mechanical Crafting.

### Coordinator

- Control Assembly ×1
- Surveying Mechanism ×1
- Brass Casing ×1
- Electron Tube ×1
- Map ×1
- Redstone ×2

Manufacturing: Mechanical Crafting.

A Designator is not a crafting ingredient.

### Spotter

- Optical Assembly ×1
- Surveying Mechanism ×1
- Copper Casing ×1
- Compass ×1
- Map ×1

Manufacturing: Mechanical Crafting.

---

## 4. Mechanical Crafting layout requirements

Previously established layout dimensions:

| Item | Crafting layout |
|---|---|
| Designator Mk I | 5×5 |
| Coordinator | 5×5 |
| Spotter | 4×4 |

### Spotter — recorded arrangement

The following 4×4 ingredient grouping was approved:

```text
.       Compass   .       .
Optical Map       .       .
.       Surveying Copper  .
.       .         .       .
```

Each named entry represents a separate ingredient:

- Optical = Optical Assembly
- Map = Map
- Surveying = Surveying Mechanism
- Copper = Copper Casing
- Compass = Compass

There is no combined "Surveying Casing" ingredient.

The Designator and Coordinator do not yet have final approved 5×5 layouts.

## 5. Designator capacity upgrades

These are not Mechanical Crafting recipes.

Mk II–V upgrades use the existing Designator upgrade UI and consume materials from the player's inventory.

Costs are cumulative totals for the target tier. Upgrading from an existing tier consumes only the difference between the current and target tier.

| Material             | Mk II | Mk III | Mk IV | Mk V |
| -------------------- | ----- | ------ | ----- | ---- |
| Precision Mechanisms | 2     | 6      | 12    | 20   |
| Brass Sheets         | 8     | 16     | 28    | 44   |
| Electron Tubes       | 2     | 6      | 12    | 20   |
| Polished Rose Quartz | 2     | 4      | 8     | 12   |
| Sturdy Sheets        | 0     | 2      | 6     | 12   |
| Optical Assemblies   | 0     | 1      | 2     | 3    |
| Surveying Mechanisms | 0     | 0      | 1     | 2    |
| Control Assemblies   | 0     | 0      | 0     | 1    |

Approved rules:

- Direct selection of target tier.
- Cumulative cost model.
- Previous tiers must not be charged twice.
- Validate all ingredients before consuming anything.
- Insufficient materials must consume nothing.
- Sturdy Sheets are required from Mk III onward.
- No dedicated upgrade machine.
- Upgrade UI remains vertically scrollable.

## 6. Heaven's Fury — Mk VI

Heaven's Fury is the direct upgrade of Mk V.

Approved manufacturing route:

1. Create an Ascension Core using Mechanical Crafting.
2. Nether Star must be included in the Ascension Core recipe.
3. Combine the Ascension Core shapelessly with a fully upgraded Mk V Designator.
4. The shapeless recipe transforms the Mk V Designator into Heaven's Fury.

This route avoids requiring Mechanical Crafting to preserve the Designator's NBT and persistent data.

The transformation must preserve:

- Mk V upgrade history.
- All installed upgrades.
- Magazine contents.
- Recharge progress.
- Persistent identity.
- Cannon binding.

If any data cannot be safely transferred, the operation must fail without consuming the Mk V Designator or ingredients.

An incomplete Mk V cannot be transformed.

### Ascension Core recipe

Confirmed:

- Mechanical Crafting.
- Nether Star is required.

Not yet confirmed:

- Exact ingredient quantities.
- Other ingredients.
- Final crafting layout.

Previously suggested additional ingredients were not approved and must not be treated as established.

## 7. Outstanding recipe work

- Finalise the three intermediate-component ingredient lists.
- Design the exact Create assembly sequences.
- Finalise the Designator 5×5 Mechanical Crafting layout.
- Finalise the Coordinator 5×5 Mechanical Crafting layout.
- Finalise the Ascension Core ingredients and crafting layout.
- Verify all final-tool ingredient quantities.
- Verify all recipes against the target Create/CBC environment.

Do not silently change ingredients, quantities, components or manufacturing methods.
