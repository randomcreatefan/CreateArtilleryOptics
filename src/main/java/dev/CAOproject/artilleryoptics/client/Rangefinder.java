package dev.CAOproject.artilleryoptics.client;

import dev.CAOproject.artilleryoptics.hud.RangeReadout;
import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.Entity;
import net.minecraft.util.hit.HitResult;

/**
 * Continuous rangefinder: one block raycast from the camera along the view direction, once per client tick, up to
 * {@link RangeReadout#RAYCAST_LIMIT} blocks (a sanity bound, not a range limit). It reads the client's own loaded world, so terrain the client has not
 * received is not seen: a ray that finds no block (open sky, or chunks that are not loaded) reports unknown, NaN, shown as "----".
 * Display only; nothing here is authoritative. NOT compiled or tested through Loom yet.
 */
public final class Rangefinder {
    private static volatile double distance = Double.NaN;
    private static volatile double[] hit;

    private Rangefinder() {}

    public static double distance() { return distance; }

    /** The block point under the crosshair (x, y, z; on a top face, that face's height), or null when unknown. */
    public static double[] hit() { return hit; }

    public static void clear() { distance = Double.NaN; hit = null; }

    public static void update(MinecraftClient client) {
        Entity camera = client.getCameraEntity();
        if (camera == null || client.world == null) {
            distance = Double.NaN;
            hit = null;
            return;
        }
        HitResult result = camera.raycast(RangeReadout.RAYCAST_LIMIT, 1.0F, false);
        boolean block = result.getType() == HitResult.Type.BLOCK;
        distance = block ? result.getPos().distanceTo(camera.getCameraPosVec(1.0F)) : Double.NaN;
        hit = block ? new double[] {result.getPos().x, result.getPos().y, result.getPos().z} : null;
    }
}
