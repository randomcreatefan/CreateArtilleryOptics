// Artillery Optics: hobby Minecraft 1.20.1 (Fabric) mod, addon for Create Big Cannons.
// Cannons, targets, probes and firing solutions here are in-game blocks, entities and coordinates only.
package dev.CAOproject.artilleryoptics.sim;

/**
 * World operations required by the simulator. Implementations must be read-only and must
 * never force-load chunks. UNLOADED means the requested ray crossed unavailable terrain.
 */
public interface ProbeWorld {
    boolean isLoaded(Vec3d position);

    TraceResult traceBlocks(Vec3d start, Vec3d end);

    /** Fluid drag at this position, or zero when the position is not in a fluid. */
    double fluidDragAt(Vec3d position);

    enum TraceStatus { HIT, MISS, UNLOADED }

    record TraceResult(TraceStatus status, Vec3d hitPosition, String blockId) {
        public static TraceResult hit(Vec3d position, String blockId) {
            return new TraceResult(TraceStatus.HIT, position, blockId);
        }

        public static TraceResult miss() {
            return new TraceResult(TraceStatus.MISS, null, null);
        }

        public static TraceResult unloaded() {
            return new TraceResult(TraceStatus.UNLOADED, null, null);
        }
    }
}
