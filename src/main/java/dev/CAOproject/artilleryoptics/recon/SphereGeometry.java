// Artillery Optics: hobby Minecraft 1.20.1 (Fabric) mod, addon for Create Big Cannons.
// Cannons, targets, probes and firing solutions here are in-game blocks, entities and coordinates only.
package dev.CAOproject.artilleryoptics.recon;

import dev.CAOproject.artilleryoptics.sim.Vec3d;

/**
 * Which blocks lie inside an observation sphere. The sphere is centred on an exact point (the probe's landing
 * position). A block belongs to it when the centre of that block is at most {@code radius} from the sphere centre
 * (boundary inclusive). Pure geometry: no world access.
 */
public final class SphereGeometry {
    @FunctionalInterface
    public interface BlockVisitor {
        void visit(int x, int y, int z);
    }

    private SphereGeometry() {}

    public static boolean contains(Vec3d center, double radius, int x, int y, int z) {
        double dx = x + 0.5 - center.x();
        double dy = y + 0.5 - center.y();
        double dz = z + 0.5 - center.z();
        return dx * dx + dy * dy + dz * dz <= radius * radius;
    }

    /** Inclusive block bounds that contain the sphere: {minX, maxX, minY, maxY, minZ, maxZ}. */
    public static int[] bounds(Vec3d center, double radius) {
        return new int[] {
            (int) Math.floor(center.x() - radius - 0.5), (int) Math.ceil(center.x() + radius - 0.5),
            (int) Math.floor(center.y() - radius - 0.5), (int) Math.ceil(center.y() + radius - 0.5),
            (int) Math.floor(center.z() - radius - 0.5), (int) Math.ceil(center.z() + radius - 0.5)};
    }

    /** Visits every block of the sphere exactly once, in a deterministic order (x, then y, then z ascending). */
    public static void forEachBlock(Vec3d center, double radius, BlockVisitor visitor) {
        if (!(radius > 0.0)) return;
        int[] box = bounds(center, radius);
        int minX = box[0], maxX = box[1], minY = box[2], maxY = box[3], minZ = box[4], maxZ = box[5];
        for (int x = minX; x <= maxX; x++) {
            for (int y = minY; y <= maxY; y++) {
                for (int z = minZ; z <= maxZ; z++) {
                    if (contains(center, radius, x, y, z)) visitor.visit(x, y, z);
                }
            }
        }
    }

    public static int countBlocks(Vec3d center, double radius) {
        int[] count = {0};
        forEachBlock(center, radius, (x, y, z) -> count[0]++);
        return count[0];
    }
}
