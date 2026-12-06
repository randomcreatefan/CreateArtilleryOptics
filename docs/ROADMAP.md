# Artillery Optics roadmap (implementation delta, archived)

> **Context:** a hobby Minecraft 1.20.1 (Fabric) addon for the Create Big Cannons mod. Everything here is game mechanics: in-game items, blocks, block units and tick timing. No real-world systems are modelled or referenced.

Source: planning delta written by Gabe and ChatGPT. Requirements below are condensed but complete; each section ends
with Claude's feasibility verdict against the target stack (Fabric 1.20.1, Create Fabric 0.5.1-j, CBC 5.8.2).
Standing rules: never modify CBC's projectile physics, never remove real projectile spread, never bypass CBC
firing restrictions, keep the physics validator and all regression tests, server-side authority for everything,
unknown terrain stays unknown, stale data is never shown as current.

Verdict scale: **DOABLE**, **DOABLE (caveats)**, **NEEDS DECISION**, **NOT AS WRITTEN**.

## Order of work

(M0 done in 0.5.x; M1 core done in 0.6.0) M0 finish current tasks (probe result lifetime and HUD results view, dial fixes) -> M1 Designator tiers + magazine ->
M2 landing-sphere reconnaissance (replaces the ray fan) -> M3 Coordinator identity, registry, authorization ->
M4 cannon registration and states -> M5 tactical map -> M6 Spotters + deployment markers -> M7 intelligence history ->
M8 coordinated volleys. M3 is the dependency for M4-M8; M2 is the dependency for M6-M7.

## Progress

- 0.7.0-dev: capacity revision, five range bands, Heaven's Fury, ranges config, results panel kept until the next salvo,
  placeholder Coordinator and Spotter items. Details and per-layer status: `docs/M2-BANDS.md`, `docs/ROADMAP-V2-NOTES.md`.

- 0.6.0: M1 implemented. Tiers stored on the Designator item, per-player persistent magazine (settled lazily from world
  time), salvo size = whole magazine (up to 20), per-mount cooldown removed, upgrade screen (sneak + use in the air) with
  server-side purchase, costs in `config/artillery_optics/tier_costs.json` (placeholders), top bar replaces the panel.
  Not started: M2 landing-sphere recon, M3 Coordinator, the overlay mode, Spotters, punch cards.

## 0. Terminology gap (blocking)

The delta refers to Designators, Coordinators, Spotters, an "existing incremental plan", a "player-persistent magazine"
and an ADD-button registration workflow. The code today has one item (the Artillery Sight, linked to one mount) and a
per-mount 30 s salvo cooldown. Claude has not seen the base plan. Until told otherwise Claude treats the current
Artillery Sight as the Designator and will rename it. The magazine rules in section 9 say "existing rules remain
unchanged", so they must be supplied before M1.

## 1. Designator upgrades (M1)

- Sneak + right-click air opens an upgrade menu; tiers are permanent per item, not transferable.
- Tiers (probe capacity): Mk I 5, Mk II 8, Mk III 12, Mk IV 16, Mk V 20. Mk V particularly expensive.
- Menu shows the four higher tiers, benefits, costs, affordability; any target tier can be bought directly and costs
  the cumulative price of every intervening tier (Mk I -> Mk V pays II + III + IV + V).
- Capability families: visualization, mapping, ballistics, multi-target analysis, terrain analysis.
- Upgrades must improve real functionality, not just displayed values.

Verdict: **DOABLE (caveats)**. Needs a server-side screen handler plus client screen, tier stored in item NBT, cost logic
as pure Java with tests. Material costs and numeric effects are undecided (outstanding decision 2).
Caveats: (a) "improved numerical precision" cannot be a real upgrade: the force model already matches CBC to ~1e-17
and replays real shells exactly, so tiering it would be cosmetic, which the delta itself forbids. Replace with
terrain-aware impact prediction, a spread cone, and honest handling of unloaded or unknown terrain. (b) Tier on the item
can be duplicated by NBT copying; acceptable for "permanent per item", but it is not anti-dupe.
Capability feasibility: visualization DOABLE; mapping DOABLE within loaded chunks; ballistics DOABLE after reframing;
multi-target analysis needs M3-M8; terrain analysis (elevation, slopes, high ground, visibility by raycast) DOABLE.

## 2. Designator reconnaissance (M2)

- Each probe observes a **10-block-radius sphere** and reports **surface block types** (not a volumetric scan).
- Median hardness and median blast resistance over the observed surface, stored and reported separately.
- Deduplicated block type list, no counts.
- 30 s lifetime starts when the probe lands. A new salvo deletes that cannon's previous observations; other cannons'
  observations are untouched. Observations keep their cannon and probe association and live separately from active
  probe simulations. Overlapping regions merge in the map. Unknown stays unknown. Short-term pre-fire verification only.

Verdict: **DOABLE (caveats)**. A 10-radius sphere is about 4,200 block reads per landing, which is cheap. Conflicts with
current code: the 15-ray fan and the terrain columns in the side view are superseded by this and will be removed in M2.
Caveats: (a) the observation is taken at the landing point, so probes that stop at an unloaded boundary or a limit have
no landing and produce no observation; (b) unloaded parts of the sphere stay unknown; (c) vanilla hardness is -1 for
unbreakable blocks, which must be excluded from the median and flagged, not averaged in; (d) CBC decides shell
penetration with its own datapack `block_armor` values (toughness, hardness; found in the 5.8.2 jar under
`data/*/block_armor`), not vanilla numbers. Recommend reporting the CBC armor values as well, since those are the
numbers that matter for pre-fire verification. Needs a decision.

## 3. Artillery Coordination Device (M3)

- Unique persistent Coordinator ID on the item; the world registry (config, registrations, recon data) is authoritative.
- New Coordinator: new ID, empty config. NBT-copied Coordinator: new ID, keeps map access, does not inherit cannon
  registrations or battery control. Map access and battery ownership are independent.
- Registration: insert Designator, press ADD, read cannon association and identity, register, return the Designator.
  Duplicates and invalid or unbound Designators rejected; registration persists without the Designator; no size cap.
- Owner plus explicit authorization list; only authorized players issue remote fire; owner grants/revokes; operators
  keep admin authority; all checks server-side.
- Cannon states: Registered, Operational, Unavailable, Invalid. Unloaded cannons show last-known state as stale.

Verdict: **DOABLE (caveats)**. Registry as a persistent world state keyed by UUID. Caveat on duplication: the server cannot
tell an NBT copy from its original because both are byte-identical. The workable scheme is a sequence token stored in
both the item and the registry; whichever stack is used first stays authoritative and the other is detected as stale
and reissued. That means the copy can win if it is used first. This is inherent, not a bug. Registration GUI needs a
container screen (insert slot + ADD).

## 4. Coordinator tactical map (M5)

Independently toggleable layers: cannon positions, bearings, effective ranges, predicted impacts, reconnaissance
coverage, selected targets, proposed trajectories, operational status, Spotter deployment positions. Temporary Designator
observations stay visually distinct from persistent Spotter intelligence. Must not imply knowledge of unexplored terrain
or show stale cannon data as current.

Verdict: **DOABLE**. The largest UI piece; client screen with layer toggles, fed by server packets. Effective range per
cannon uses the same exact solver as the sight. Cost is UI and data sync, not feasibility.

## 5. Spotter system (M6)

Manually activated; 25-block spherical radius; 5 s cooldown; binds to one Coordinator (rebindable); observations go only
to the bound Coordinator; many Spotters per Coordinator; no automatic propagation. Each observation stores location,
dimension, data, Spotter identity, deploying player, timestamp, provenance, confidence. Registration interface undecided
(outstanding decision 1).

Verdict: **DOABLE (caveats)**. A 25-radius sphere is about 65,000 block reads per activation (low milliseconds, fine at a
5 s cooldown). Storage is the real cost: surface data for a sphere that size is tens of KB per observation, so a retention
or merge policy is needed (outstanding decision 3). Binding by item NBT has the same copy problem as section 3.
"Confidence" has no natural source for trusted server reads; Claude proposes defining it as coverage (fraction of the
sphere that was loaded and scanned).

## 6. Deployment tracking (M6)

Each activation records the deploying player's position (player, coordinates, dimension, timestamp, link to the
observation) separately from the observation. Markers expire after three in-game days, can be cleared manually and
independently, have their own map layer, and clearing never deletes the associated intelligence.

Verdict: **DOABLE**. Three in-game days is 72,000 ticks of world time; `/time set` and sleeping shift it, so decide
whether expiry follows world time or total played ticks.

## 7. Intelligence history (M7)

Latest full observation plus timestamped diffs of older versions; comparisons such as v3 vs v2 and v3 vs v1; no full copy
per version. Overlapping or contradicting observations are compared, corroboration identified, discrepancies flagged,
originals and provenance preserved, nothing silently overwritten. Versions inspectable through the Coordinator.

Verdict: **DOABLE (caveats)**. Needs a version key (proposed: fixed spatial cells) and a diff format. Caveat on
"contradiction": server reads are ground truth, so two observations can only differ because the world changed between
them, which is a change, not a conflict. Claude proposes reporting these as "changed since" with both timestamps, and
reserving "contradiction" for differing provenance or coverage. Needs a decision.

## 8. Coordinated volleys (M8)

Select cannons, select target, compute per-cannon solutions, compare flight times, choose simultaneous fire or
synchronized impact (`t_fire = t_impact - t_flight`), review readiness, explicit confirmation. Each cannon keeps its own
ammunition, charge, stress, overload and firing constraints; CBC restrictions are never bypassed. Remote fire: authorized
players only; unloaded cannons cannot fire and commands are not queued; readiness fails if state cannot be verified;
explicit confirmation.

Verdict: **DOABLE (caveats)**. (a) Solutions: an inverse ballistic solver over the exact force model; the Coordinator
computes solutions but cannot aim cannons, which are positioned by Create kinetics. (b) Firing: CBC fires through
`CannonMountBlockEntity.onRedstoneUpdate(...)` into the contraption's `fireShot`, so a remote command can drive the same
entry a redstone pulse uses and inherit CBC's own checks. Not yet verified in game. (c) Synchronized impact is only
approximate: real shells scatter in speed (recorded 7.84 to 8.50 b/t for a nominal 8.00), so flight times vary by
several percent. The UI should show an impact window, not a point. (d) Scheduled volleys should be volatile (not saved
across restarts) and re-verify each cannon at fire time; the delta must say whether one failing cannon aborts the
whole volley or only itself.

## 9. Designator magazine (M1)

Per-player persistent magazine; capacity C from the active Designator; recharge per probe `t = 30 / C` seconds
(Mk I 6 s, Mk II 3.75 s, Mk III 2.5 s, Mk IV 1.875 s, Mk V 1.5 s). Recharge progress belongs to the player, continues
when the item is stored or absent; multiple Designators share one magazine; switching to higher capacity grants nothing;
switching to lower capacity discards excess immediately and they are not restored by switching back; partial progress
is kept; all state server-authoritative and persistent.

Verdict: **NEEDS DECISION**. Implementation is straightforward (player-keyed persistent state, accrual computed lazily from
timestamps). Open: which Designator is "active" when none is held, and what capacity governs recharge while the item
is absent. The current per-mount 30 s cooldown is replaced by the magazine; the per-mount cap of five probes and the
fixed +/-6 degree fan must be generalized to 20 probes.

## 10. Verification

Tests required for: upgrade costs/tier selection/persistence; Mk V magazine; spherical boundaries; observation expiry and
per-cannon clearing; surface block identification with both properties; Coordinator identity and NBT duplication;
authorization grant/revoke; Spotter binding/rebinding; marker expiry and independent clearing; history comparison and
contradictions; remote-fire readiness and unloaded rejection; persistence across restarts. Keep the physics validator.

Verdict: **DOABLE (caveats)**. Logic will be written as pure Java with codecs so it is unit-testable here. Restart
persistence and anything needing a running server can only be verified in game; each milestone ships with a manual
checklist for those.

## Decisions received after the first draft

- **Magazine (section 9):** capacity belongs to the active Designator; recharge progress belongs to the player; an empty
  magazine always refills in 30 s; recharge runs whether or not a Designator is held; higher capacity grants nothing,
  lower capacity discards excess at once and it is not restored; partial progress is kept. Implemented as pure Java in
  `designator/` (`DesignatorTier`, `TierCosts`, `ProbeMagazine`) with tests. Still open: which Designator is "active"
  when none is held (proposal: the held one, and capacity stays at its last value while none is held).
- **Coordinator ADD (section 3):** insert a bound Designator, press ADD in a UI, read its cannon identity, register in a
  searchable and filterable battery list, return the Designator. One Designator per cannon and one cannon per
  Designator; duplicates and invalid or unbound Designators rejected; Designators are tokens, not consumed; registration
  outlives the item; invalidating a cannon's identity invalidates its registration. Proposed identity: dimension plus
  mount position; an Invalid registration stays Invalid until re-added.
- **Block properties (section 2):** investigate and document all relevant values, keep hardness and blast resistance
  separate. Done: `docs/BLOCK-PROPERTIES.md` (four values from two systems).
- **Volleys (section 8):** default is to skip any cannon that is not ready when it is due, never queue it, continue with
  the others, and report each skipped cannon with its reason. Handling is configurable. Interpretation to confirm: a
  synchronized-impact plan schedules different fire times per cannon by design, so readiness is rechecked at each
  cannon's own fire time.
- **Marker expiry (section 6):** real elapsed time, three in-game days = 60 real minutes; sleeping, `/time set` and tick
  warping do not matter; expiry timestamps persist across restarts; clearing a marker never deletes its observations.
  Consequence: the clock is wall-clock time, so downtime counts toward expiry and a changed system clock shifts it.

## Visual and interface direction (second delta, Perplexity + GPT)

Status labels: A = accepted decision, R = Claude recommendation, U = unresolved.

- A: design philosophy "make it look like machinery, make it work like software"; usability beats simulated authenticity.
- A: Plotting Room look (iron, brass, slate and chalk, paper and ink; verdigris = ready, amber = pending, red = faults only);
  layers Machine / Live / Record; certainty vocabulary Unknown, Estimated, Stale, Confirmed, Live, never by colour alone.
- A: stepped mechanical animation only when it signals a state change.
- A: the Designator keeps its established layout (mill-dotted sight, single-raycast rangefinder, left XZ radar, Y
  cross-section with Ctrl+scroll traversal centred on the centremost probe, existing elevation graph, top bar); restyle in
  place. NOTE: none of this exists in the code yet and its spec has not been seen by Claude.
- A: unknown terrain is never drawn as flat or interpolated; hatching is accepted for unobserved terrain.
- A: Optics Net, Signal Mast networking, custom packet network, Redstone Link/Display Link integration are discarded. The one
  wireless flow is Spotter -> Coordinator observations. Punch cards are retained (paper look, JSON export like a Create
  schematic). Perplexity's fixed sizes and key map are withdrawn; `R` already launches probes; check new keys against
  vanilla, Create and CBC.
- U: Coordinator firing authority and its authorization/revocation model; Spotter wireless range and conditions;
  exact transport; final responsive sizing; extra range and measurement tools.
- R: Spotter -> Coordinator as a server-side function call writing into the bound Coordinator's registry entry, behind a
  reach-policy hook that defaults to "always"; no packets or entities.
- R: layout by anchors and priorities with a minimum text size, dropping low-priority elements instead of shrinking.
- R: cache hatch and map textures, rebuild only when data changes; measure before claiming performance (batteries of 150
  cannons need staggered verification, never every cannon every tick).
- R: Ctrl+scroll needs an in-world scroll hook (a mixin) and a conflict check against Create; "hovered" implies a
  cursor-driven screen, which needs to be confirmed against the held-item HUD currently in the code.

## Answers received (round 3): interface decisions

All three instruments are handheld items; no placed blocks. The Coordinator looks like a brass-framed map; the recon
tool's look is undecided. Gabe's answers (and the defaults he accepted) override Perplexity's proposal where they conflict.

Designator overlay
- Right-click opens a full overlay (other right-click contexts: sneak + air = upgrade menu, cannon mount = link,
  any other block = overlay). It takes over every keybind except walking. Mouse-look stays on by default; a key toggles
  a free cursor.
- Pass-through inputs: WASD, jump, F2, F3, F4 only. Closes on Esc, a close (X) button in the corner, or death.
  Damage does not close it (intentional; consider a config switch).
- The minimal held-item HUD stays while the overlay is closed. Overlay keys are rebindable under an Artillery Optics
  controls category. The overlay keymap itself is to be decided by Gabe, Claude and GPT; `R` keeps launching probes.
- The OBSERVE / RANGE / PLOT modes are dropped (inspiration only). Rangefinder is continuous under the crosshair and
  shows "----" for unknown. Firing solutions use the loaded charge only.
- Everything is shown in blocks and degrees (north = 0, clockwise). Impact scatter is shown as an estimate.
- The bore-angle dial built in 0.4.0 is the "elevation graph" piece (wrong name) and its design is accepted. The "top
  bar" is the 0.4.0 tooltip panel compressed into a narrow bar; placement is open to suggestion.
- Target IDs are a truncated ISO timestamp (proposal, not final).
- Certainty, lifetimes: probe sphere within 30 s = Live, then fades to Stale, removed on the next salvo or after 5
  minutes; predicted impacts and solutions = Estimated; Spotter scans = Confirmed at the moment of scan, then Stale;
  unscanned = Unknown. No manual promotion of server-read data.

Coordinator
- Item with a persistent ID (so the NBT-copy caveat in section 3 stands). One slot accepts Designators (registers a
  cannon) and recon tools (Spotters); the recon tool list is a separate tab. Battery groups are optional, to help
  coordinate larger groups of groups. Rounds and barrel wear are dropped (spec mistake).
- Grid references: world-wide 100-block cells. Volley sequencer is plan and preview only until firing authority is
  decided; T0 is shown on screen only (no COUNT/MARK outputs). Owner/authorization list gates map access and
  registration edits. Cannon identity is dimension + mount position; Invalid is sticky until re-added.

Spotter
- Both the automatic 25-block scan and the manual report form exist, configurable; auto scan triggered by item use is
  preferred. Delivery: same dimension, no distance limit, Coordinator reachable. Retention: 200 observations and 5
  versions each per Coordinator.

Punch cards, assets, server
- JSON export has no schema yet; saved under a relevant folder, else the config folder. Cards are records, revalidated
  on load, and grant no authority.
- Placeholder assets: hue-shifted vanilla item textures until real textures arrive. Sounds: vanilla and Create.
  Reduced-motion setting: yes. Layout anchored, drop low-priority elements below 854x480 at GUI scale 2.
- Mod required on both client and server. Performance: benchmark idle, with a Coordinator open, and while firing;
  derive the default cannon cap from how much Gabe's PC can take before it is unenjoyable. Costs, volley policy and
  similar settings live in a new folder under the config directory. The active Designator for the magazine is the held one.

## Outstanding decisions

1. Spotter registration interface. 2. Upgrade material costs and numeric effects. 3. Performance limits and storage
policy. Added by Claude: 4. the base plan and magazine rules (section 0/9); 5. vanilla vs CBC armor values (section 2);
6. definition of "contradiction" and "confidence" (sections 5, 7); 7. volley abort policy (section 8); 8. marker expiry
clock (section 6).
