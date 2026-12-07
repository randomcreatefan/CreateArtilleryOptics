// Artillery Optics: hobby Minecraft 1.20.1 (Fabric) mod, addon for Create Big Cannons.
// Cannons, targets, probes and firing solutions here are in-game blocks, entities and coordinates only.
package dev.CAOproject.artilleryoptics.client;

import java.util.List;

/** Client-side holder of the last solved target. Display only; the server computed every line. NOT compiled or tested through Loom yet. */
public final class TargetState {
    public record Target(String id, List<String> lines, double x, double y, double z) {}

    private static volatile Target current;

    private TargetState() {}

    public static Target get() { return current; }

    public static void set(Target target) { current = target; }

    public static void clear() { current = null; }
}
