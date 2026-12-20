# Artillery Optics

**A standalone artillery sight and virtual reconnaissance addon for Create Big Cannons.**

Artillery Optics (AO) is a hobby Minecraft mod for Fabric 1.20.1. It adds in-game artillery instruments, ballistic simulation, probe-based reconnaissance, firing solutions, and tools for interacting with Create Big Cannons.

It is designed around the mechanics of Minecraft: blocks, items, block coordinates, game ticks, and modded cannon behaviour. Its simulation and features are intended exclusively for the Minecraft environment.

> [!NOTE]
> **A small reality check before we begin:**
>
> Artillery Optics is a hobby project made by a tired nobody in their spare time. It's built out of curiosity, stubbornness, questionable engineering decisions, and a frankly unreasonable amount of enthusiasm.
>
> It is not a commercial product, a professional software package, or the result of a dedicated development team. Mistakes happen. Things break. Documentation gets forgotten. Sometimes the code works for reasons nobody fully understands.
>
> **Please don't judge too harshly. I'm doing my best.**
> For more info on disclaimers, please read [`DISCLAIMER.md`](disclaimer.md)
> For more details on the madness, please read [`pleasereadthisseriouslyipromiseitsworthitiwrotethiswhilesleepdeprived.md`](pleasereadthisseriouslyipromiseitsworthitiwrotethiswhilesleepdeprived.md)

---

## Project status

| Property | Value |
|---|---|
| Project | Artillery Optics |
| Minecraft | 1.20.1 |
| Mod loader | Fabric |
| Project version | 0.7.1 |
| Current revision status | Compiled and runtime-tested in game by the maintainer for each real version; per-patch notes may lag (see [`docs/REVISIONS.md`](docs/REVISIONS.md)) |

Artillery Optics is actively developed. Features and implementation details may change between revisions.

**Revision status matters:** written, compiled, tested, and verified in-game are separate milestones. A feature being implemented does not automatically mean it has been compiled or tested successfully.

For detailed development history and per-revision changes, see [`docs/REVISIONS.md`](docs/REVISIONS.md).

> [!WARNING]
> **Pre-1.0 development notice**
>
> Artillery Optics is under active development and has not reached version 1.0.
>
> Everything is subject to change, potentially and substantially. Features may be redesigned, removed, replaced, or behave differently between revisions. Configuration formats, APIs, data structures, mechanics, and other implementation details may change without preserving compatibility with previous versions.
>
> **Breaking changes are expected. Backwards compatibility is not guaranteed.**
>
> Existing worlds, configurations, and installations may require adjustments when updating. Always keep backups before installing a newer development revision.
> Please refer to [`DISCLAIMER.md`](/DISCLAIMER.md) for more details 

## Compatibility

The project targets the following environment:

| Dependency | Target version |
|---|---|
| Minecraft | 1.20.1 |
| Fabric Loader | Compatible 1.20.1 release |
| Fabric API | 0.92.x |
| Create Fabric | 0.5.1-j |
| Create Big Cannons | 5.8.2 (Fabric) |

Other versions are not guaranteed to work.

## Features

### Artillery Designator

The Designator is the primary player-facing instrument. It links to an assembled Create Big Cannons cannon mount and provides tools for inspecting the cannon and planning probe salvos.

Features include:

- Multiple upgrade tiers, from Mk I to Mk V.
- Cannon linking and configurable link range.
- Banded probe salvos.
- Persistent, player-owned ammunition capacity and recharge.
- An upgrade interface.

### Ballistics simulation

AO contains its own ballistic simulation core, intended to reproduce relevant Create Big Cannons projectile behaviour.

The simulation includes:

- Cannon-derived launch parameters.
- Force-model calculations.
- Ballistic trajectories and flight-time estimates.
- Firing solutions for world coordinates.
- Comparisons against CBC's own force calculations.
- Projectile replay and validation tooling.

The simulation is not intended to reproduce every aspect of CBC projectile behaviour. See [`docs/CBC-5.8.2-physics-notes.md`](docs/CBC-5.8.2-physics-notes.md).

### Virtual reconnaissance

Probe salvos provide a way to observe predicted projectile trajectories and gather information about the terrain around a cannon.

The observation-scanning system is under development and disabled by default. Its implementation and configuration are documented in [`docs/M3-OBSERVATION.md`](docs/M3-OBSERVATION.md).

### Developer and debugging tools

AO includes commands for inspecting cannon state, validating simulation results, calculating firing solutions, and benchmarking performance.

These tools are useful both for development and for diagnosing differences between the simulation and actual CBC behaviour.

---

## Building

### Requirements

- A JDK to run Gradle (17 or newer; Gradle may run on 21). The code targets Java 17 (class version 61), so no Java 21-only language features or APIs are used.
- The required compile-only dependency JARs.
- A working Fabric development environment.

### Instructions

1. Place the required compile-only JARs in `libs/`. See [`libs/README.txt`](libs/README.txt).
2. Run the Gradle build:

   ```sh
   ./gradlew build
   ```

3. Find the resulting mod JAR in:

   ```text
   build/libs/
   ```

4. Install it into a compatible Fabric instance alongside Create and Create Big Cannons.

For development builds, use the repository's current source and dependency configuration. Historical setup scripts are not the recommended build workflow.

---

## Using the Designator

### Obtaining one

The Designator is available in the Creative Mode Tools tab.

A Mk I Designator can also be obtained with:

```mcfunction
/give @s artillery_optics:artillery_sight
```

Coordinator and Spotter items are also available in the Creative Mode tab.

### Linking a cannon

1. Assemble a compatible Create Big Cannons cannon.
2. Use the Designator on its cannon mount.
3. Remain within the configured link range.

The default `link_range` is 256 blocks.

Currently supported cannon configurations are limited to standard cannon mounts.

### Launching a probe salvo

Press **R** (rebindable) to launch a banded probe salvo.

The salvo is divided into five range bands:

1. Near
2. Short
3. Medium
4. Long
5. Extended

The number of probes assigned to each band depends on the Designator tier. The bands are calculated using the cannon's elevation limits and loaded charge, so the resulting objectives remain within the cannon's reachable elevation range.

See [`docs/M2-BANDS.md`](docs/M2-BANDS.md) for the banding system.

### Upgrading

Sneak and use the Designator while in the air to open the upgrade interface.

The standard upgrade progression runs from Mk I through Mk V. Upgrade costs are currently configured through the `tier_costs` section of `artillery_optics.json` and remain provisional.

### Probe capacity

| Tier | Probe capacity |
|---|---:|
| Mk I | 5 |
| Mk II | 10 |
| Mk III | 15 |
| Mk IV | 20 |
| Mk V | 25 |

One probe recharges every 30 seconds per unit of capacity.

Recharge progress belongs to the player and is saved with the world.

---

## Configuration

Configuration files are located in:

```text
config/artillery_optics/
```

| File | Purpose |
|---|---|
| `artillery_optics.json` | All mod settings in one file, with sections `ranges`, `recon`, `reference`, `rotation`, `tier_costs` and `volley` (unified since 0.7.2; old per-feature files are renamed `.old` once). Punch cards are data and stay in `punch_cards/`. |

### Ranges

The `ranges` section of `artillery_optics.json` controls:

- `link_range`
- `artillery_link_range`

Both default to 256 blocks, matching the default range of Create's Redstone Link.

### Reconnaissance

Observation scanning is disabled by default.

To enable it, set the following in the `recon` section of `artillery_optics.json`:

```json
{
  "recon": {
    "enabled": true
  }
}
```

Alternatively, use:

```mcfunction
/artilleryoptics recon on
```

See [`docs/M3-OBSERVATION.md`](docs/M3-OBSERVATION.md) for further details.

---

## Debug commands

Commands require permission level 2 unless otherwise specified. For cannon-dependent commands, stand near or look at a compatible cannon mount.

| Command | Description |
|---|---|
| `/artilleryoptics snapshot` | Reads muzzle position, bore, launch speed, spread, and ballistic parameters from the loaded cannon. |
| `/artilleryoptics reference` | Prints the reference load's launch speed at the cannon and, if a shot is loaded, the real loaded speed. |
| `/artilleryoptics oracle` | Compares AO's force model against CBC's `getForces()`. |
| `/artilleryoptics validate` | Prepares a simulation replay. Fire a real shell to compare its trajectory against the simulation. |
| `/artilleryoptics probe [1-30]` | Launches a banded probe salvo planned around the ground height near the cannon. |
| `/artilleryoptics probe fan [1-30]` | Launches the legacy probe fan around bore elevation, ignoring the cannon's elevation limits. |
| `/artilleryoptics status` | Displays relevant artillery and probe state. |
| `/artilleryoptics solve <x> <y> <z>` | Calculates low- and high-elevation firing solutions for a world coordinate. |
| `/artilleryoptics bench [iterations]` | Benchmarks cannon snapshots and range-table calculations. |

### Additional details

**Validation**

The validation command replays the first real shell from its recorded spawn state. A deviation from the simulation does not necessarily mean the projectile has reached its impact point. Compare against the shell's recorded lifetime.

**Firing solutions**

The `solve` command uses AO's ballistic model to estimate:

- Low and high elevation solutions.
- Flight time.
- Scatter.
- Reachability.

**Benchmarking**

The benchmark measures microseconds per cannon for a full snapshot and range-table calculation. It also extrapolates the cost of refreshing 150 cannons.

Run multiple iterations to obtain a more representative measurement.

---

## Core tests

The ballistic core can be tested without launching Minecraft:

```sh
./tools/run-core-tests.sh
```

These tests compare the simulation equations against hand-computed expected values.

They do **not** independently validate the model against Create Big Cannons. For that, use the oracle and validation commands in-game.

---

## Known limitations

Artillery Optics does not currently simulate every aspect of Create Big Cannons.

Known limitations include:

- Probes stop at the first solid block. Real shells may penetrate thin cover.
- Probes represent mean trajectories; actual shells scatter according to their spread.
- Supported cannons are limited to standard cannon mounts. Fixed mounts, drop mortars, and autocannons are not supported.
- Random failures and muzzle-obstruction checks are not simulated. The cannon snapshot only flags overload.
- Banded salvos plan absolute elevations across the cannon's reachable envelope; only the legacy `/artilleryoptics probe fan` debug command still fires the fixed ±6 degree fan around the bore.
- The legacy probe fan and side-view terrain columns are interim systems. Landing-sphere observations are the intended replacement.
- Range scale represents level-ground range at launch altitude, in air, ignoring terrain.

These limitations are subject to change as development progresses.

---

## Documentation

Additional technical documentation is maintained in `docs/`.

| Document | Subject |
|---|---|
| [`docs/REVISIONS.md`](docs/REVISIONS.md) | Development revision history and implementation status |
| [`docs/M2-BANDS.md`](docs/M2-BANDS.md) | Probe range-band calculations |
| [`docs/M3-OBSERVATION.md`](docs/M3-OBSERVATION.md) | Observation-scanning system |
| [`docs/CBC-5.8.2-physics-notes.md`](docs/CBC-5.8.2-physics-notes.md) | CBC physics research and simulation notes |
| [`docs/ROADMAP.md`](docs/ROADMAP.md) | Planned development |

---

## Historical development

Artillery Optics predates its Git repository.

Earlier development was conducted without source control. Source code was distributed through self-contained reconstruction scripts, which embedded the project source directly into shell scripts.

The earliest surviving source snapshot currently recovered is `0.6.1-dev`. References to an earlier `0.2.0-dev` archive exist, but its continued existence and recoverability remain unconfirmed.

By revision 28, the project had undergone substantial expansion compared with its original `0.7.0` baseline. The repository therefore begins at `0.7.1`, establishing the beginning of its version-controlled history rather than attempting to reconstruct the missing development history.

Some earlier revisions, experiments, implementation decisions, and intermediate source snapshots may be permanently lost.

Historical versions of the project's `setup.sh` scripts will be added to [`legacy/`](legacy/) at a later date. They will be preserved as archival artifacts, not recommended development workflows.

**The rest was not deleted. It was not deprecated. It was not intentionally abandoned.**

**It simply ceased to exist in any location we currently know how to find.**

Somewhere, perhaps, an ancient `setup.sh` remains.

Waiting.

Uncompiled.

Uncommitted.

Unforgiven.

And if we ever find it, we will probably put it in `legacy/`, write a disclaimer, and pretend we know what we're doing.

*Requiescat in codice.*
