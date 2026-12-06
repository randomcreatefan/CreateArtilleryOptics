# CLAUDE.md — Artillery Optics

## 1. Project Identity

**Project:** Artillery Optics (AO)  
**Repository:** `https://github.com/randomcreatefan/CreateArtilleryOptics`  
**Platform:** Minecraft Java Edition  
**Minecraft Version:** 1.20.1  
**Mod Loader:** Fabric  
**Language:** Java  
**Project Status:** Pre-release, version 0.7.1

Artillery Optics is a hobbyist Minecraft mod and addon for the Create Big Cannons mod ecosystem.

It extends Minecraft's fictional Create Big Cannons gameplay with optical aiming, trajectory simulation, in-game reconnaissance, and coordinated cannon operation.

**This repository contains software exclusively intended to operate within Minecraft.**

All references to artillery, cannons, ammunition, ballistics, targeting, reconnaissance, firing solutions, and related terminology refer to fictional Minecraft gameplay mechanics and in-game objects.

The project does not interface with, control, or provide software for real-world weapons, military equipment, or physical targeting systems.

## 2. Technical Environment

The project targets the following dependency environment:

| Component | Target |
|---|---|
| Minecraft | 1.20.1 |
| Mod Loader | Fabric |
| Fabric API | 0.92.x |
| Create Fabric | 0.5.1-j |
| Create Big Cannons | 5.8.2 (Fabric) |
| Java compatibility | Java 17 |
| Gradle runtime | Java 21 is acceptable |

### Java compatibility requirements

Minecraft 1.20.1 requires Java 17 compatibility.

- Compile project code for Java 17.
- Do not introduce Java 21-only language features or APIs.
- Gradle itself may run using Java 21.
- Do not confuse the Gradle runtime version with the project's Java compatibility target.

## 3. Project Architecture and Scope

Artillery Optics is intended to integrate with the existing Minecraft Create Big Cannons ecosystem rather than replace it.

Its functionality is implemented through Minecraft's modding APIs and the existing game mechanics exposed by its dependencies.

The project includes several interconnected systems:

- **Artillery sights:** In-game optical interfaces for observing and aiming fictional cannons.
- **Ballistic simulation:** Mathematical trajectory calculations used to estimate projectile behaviour within Minecraft.
- **Reconnaissance:** In-game observation and terrain information obtained through temporary Minecraft projectile entities.
- **Cannon linking:** Associations between optical equipment and compatible in-game cannon mounts.
- **Coordinated operation:** Systems for organizing multiple linked in-game cannons around coordinate-based objectives.
- **Equipment progression:** Player-owned upgrades, capacity limits, and recharge mechanics.
- **Developer tooling:** Debug commands, simulation utilities, and automated core tests.

These systems are designed around Minecraft's world coordinates, block geometry, entity simulation, game ticks, and mod APIs.

Do not interpret their names as indications of real-world functionality.

## 4. Development Philosophy

The project is developed incrementally.

Priorities, in order of importance:

1. Correctness within the target Minecraft environment.
2. Compatibility with the pinned dependency versions.
3. Maintainable architecture.
4. Predictable gameplay behaviour.
5. Performance and resource efficiency.
6. Documentation.

Prefer integrating with existing project abstractions over introducing unnecessary frameworks or duplicate systems.

Avoid speculative redesigns when a focused implementation is sufficient.

Do not silently remove existing functionality to simplify a change.

Preserve established behaviour unless the requested task explicitly requires changing it.

## 5. AI-Assisted Development

Artillery Optics is an AI-assisted hobby project.

AI tools are used to assist with code generation, implementation, investigation, debugging, and documentation.

Generated output is not automatically considered correct or accepted.

The project maintainer retains responsibility for:

- Defining requirements and architecture.
- Reviewing proposed implementations.
- Deciding which changes are accepted.
- Building the project.
- Testing functionality in Minecraft.
- Identifying and reporting defects.
- Maintaining the repository.

**Do not assume that generated code has been compiled, tested, or approved merely because it exists in the repository.**

When uncertain, explicitly distinguish between verified behaviour, inferred behaviour, and proposed behaviour.

## 6. Repository and Git Workflow

The Git repository is the canonical source of truth.

Before making changes:

1. Inspect the repository's current state.
2. Read relevant documentation.
3. Identify the specific files involved in the requested task.
4. Inspect existing implementations before proposing replacements.
5. Check the current Git branch and working tree.

When implementing a task:

- Keep changes scoped to the requested functionality.
- Avoid unrelated refactoring.
- Preserve existing formatting and conventions.
- Do not overwrite unrelated user changes.
- Do not modify generated build artifacts unless explicitly requested.
- Do not modify version numbers without authorization.

When finished:

- Run relevant tests where possible.
- Report which tests were actually executed.
- Report any tests that could not be run.
- Clearly identify modified files.
- Provide changes as a reviewable Git patch when appropriate.

Do not claim that a build or test succeeded without actually executing it.

Do not push commits, rewrite repository history, or change remote repository settings without explicit authorization.

## 7. Testing and Verification

The project includes automated tests for portions of its implementation.

Use existing test scripts where relevant, particularly:

`tools/run-core-tests.sh`

Testing should distinguish between:

- Pure Java logic that can be tested independently.
- Minecraft-dependent code requiring the game environment.
- Integration behaviour requiring the actual mod dependencies.
- Gameplay behaviour requiring an in-game test.

A successful unit test does not establish that the complete mod works correctly.

Likewise, a successful compilation does not establish that gameplay behaviour is correct.

The maintainer performs final compilation and in-game verification.

## 8. Documentation

Documentation is maintained alongside the source code.

Relevant documents may include:

- `README.md`
- `DISCLAIMER.md`
- `docs/REVISIONS.md`
- `docs/M2-BANDS.md`
- `docs/M3-RECON.md`
- `docs/CBC-5.8.2-physics-notes.md`
- `docs/ROADMAP.md`

Documentation may lag behind implementation.

When investigating a feature, inspect the actual source code rather than treating documentation as definitive.

If implementation and documentation disagree:

1. Identify the discrepancy.
2. Determine which behaviour is currently implemented.
3. Avoid silently changing either side.
4. Report the discrepancy to the maintainer.

Do not invent project requirements based solely on outdated documentation.

## 9. Versioning

The project follows a conventional three-component version scheme:

`MAJOR.MINOR.PATCH`

The current project version is **0.7.1**.

Development revision identifiers are historical/internal identifiers and are not part of the canonical project version.

Do not introduce revision suffixes or development labels into the canonical version without explicit authorization.

As a pre-1.0 project, compatibility and APIs may change between releases.

## 10. General Instructions

When working on Artillery Optics:

- Treat this as a Minecraft modding project.
- Keep implementation decisions grounded in the actual game environment.
- Prefer existing Minecraft, Fabric, Create, and Create Big Cannons APIs.
- Avoid introducing unnecessary dependencies.
- Preserve Java 17 compatibility.
- Do not assume unverified behaviour.
- Ask for clarification when requirements are genuinely ambiguous.
- Report limitations honestly.
- Prioritize working, testable implementations over speculative architecture.

The goal is not to produce the largest implementation possible.

The goal is to produce a reliable, maintainable Minecraft mod that does what its maintainer intends.
