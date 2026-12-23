// Artillery Optics: hobby Minecraft 1.20.1 (Fabric) mod, addon for Create Big Cannons.
// Cannons, targets, probes and firing solutions here are in-game blocks, entities and coordinates only.
package dev.CAOproject.artilleryoptics.history;

/**
 * Where an observation came from. Kept on every history version so originals and provenance are never lost. SITE is the automatic
 * survey of the ground around a registered cannon. It is persisted by ordinal: new values only ever go at the end.
 */
public enum Provenance { PROBE, SPOTTER, SITE }
