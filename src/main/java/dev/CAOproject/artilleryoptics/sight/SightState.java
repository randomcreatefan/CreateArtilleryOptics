// Artillery Optics: hobby Minecraft 1.20.1 (Fabric) mod, addon for Create Big Cannons.
// Cannons, targets, probes and firing solutions here are in-game blocks, entities and coordinates only.
package dev.CAOproject.artilleryoptics.sight;

import net.minecraft.network.PacketByteBuf;

/** Server-to-client snapshot of everything the sight HUD shows. All values are computed on the server. */
public record SightState(
    Code code,
    String message,
    boolean hasBore,
    float boreElevationDegrees,
    /** Compass bearing of the bore: 0 = north, 90 = east, 180 = south, 270 = west. */
    float boreBearingDegrees,
    boolean hasLoad,
    String projectileKey,
    float launchSpeed,
    float stress,
    int maxSafeCharges,
    boolean overloaded,
    float spread,
    float maxScatterDegrees,
    /** Level-ground range at the bore elevation; negative when unknown. */
    float levelRangeAtBore,
    /** Level-ground range for elevations RANGE_FIRST_DEGREES + i * RANGE_STEP_DEGREES; negative = none. */
    float[] rangeTable,
    int cooldownTicks,
    int activeProbes,
    /** Designator tier ordinal (0 = Mk I). */
    int tier,
    int magazineProbes,
    int magazineCapacity,
    /** Ticks until the next probe is recharged; 0 when the magazine is full. */
    float ticksToNextProbe,
    /** Greatest range the band planner covers for this cannon, charge and ground (at most 600 blocks); negative when unknown. */
    float reachBlocks
) {
    public enum Code {
        OK, NO_LOAD, NOT_LINKED, MOUNT_MISSING, MOUNT_UNLOADED, OTHER_DIMENSION, TOO_FAR, NO_CANNON, UNSUPPORTED
    }

    public static final int RANGE_FIRST_DEGREES = 5;
    public static final int RANGE_STEP_DEGREES = 5;
    public static final int RANGE_COUNT = 17; // 5..85 degrees

    public static SightState problem(Code code, String message) {
        return new SightState(code, message, false, 0, 0, false, "", 0, 0, 0, false, 0, 0, -1,
            new float[RANGE_COUNT], 0, 0, 0, 0, 0, 0, -1F);
    }

    public SightState withMagazine(int tier, int probes, int capacity, float ticksToNext) {
        return new SightState(code, message, hasBore, boreElevationDegrees, boreBearingDegrees, hasLoad, projectileKey,
            launchSpeed, stress, maxSafeCharges, overloaded, spread, maxScatterDegrees, levelRangeAtBore, rangeTable,
            cooldownTicks, activeProbes, tier, probes, capacity, ticksToNext, reachBlocks);
    }

    public void write(PacketByteBuf buf) {
        buf.writeEnumConstant(code);
        buf.writeString(message, 256);
        buf.writeBoolean(hasBore);
        buf.writeFloat(boreElevationDegrees);
        buf.writeFloat(boreBearingDegrees);
        buf.writeBoolean(hasLoad);
        buf.writeString(projectileKey, 128);
        buf.writeFloat(launchSpeed);
        buf.writeFloat(stress);
        buf.writeVarInt(maxSafeCharges);
        buf.writeBoolean(overloaded);
        buf.writeFloat(spread);
        buf.writeFloat(maxScatterDegrees);
        buf.writeFloat(levelRangeAtBore);
        buf.writeVarInt(rangeTable.length);
        for (float value : rangeTable) buf.writeFloat(value);
        buf.writeVarInt(cooldownTicks);
        buf.writeVarInt(activeProbes);
        buf.writeVarInt(tier);
        buf.writeVarInt(magazineProbes);
        buf.writeVarInt(magazineCapacity);
        buf.writeFloat(ticksToNextProbe);
        buf.writeFloat(reachBlocks);
    }

    public static SightState read(PacketByteBuf buf) {
        Code code = buf.readEnumConstant(Code.class);
        String message = buf.readString(256);
        boolean hasBore = buf.readBoolean();
        float elevation = buf.readFloat();
        float bearing = buf.readFloat();
        boolean hasLoad = buf.readBoolean();
        String projectileKey = buf.readString(128);
        float speed = buf.readFloat();
        float stress = buf.readFloat();
        int maxSafe = buf.readVarInt();
        boolean overloaded = buf.readBoolean();
        float spread = buf.readFloat();
        float scatter = buf.readFloat();
        float levelRange = buf.readFloat();
        int rangeCount = Math.min(buf.readVarInt(), 64);
        float[] ranges = new float[rangeCount];
        for (int i = 0; i < rangeCount; i++) ranges[i] = buf.readFloat();
        int cooldown = buf.readVarInt();
        int active = buf.readVarInt();
        int tier = buf.readVarInt();
        int magazineProbes = buf.readVarInt();
        int magazineCapacity = buf.readVarInt();
        float ticksToNext = buf.readFloat();
        float reach = buf.readFloat();
        return new SightState(code, message, hasBore, elevation, bearing, hasLoad, projectileKey, speed, stress,
            maxSafe, overloaded, spread, scatter, levelRange, ranges, cooldown, active, tier, magazineProbes,
            magazineCapacity, ticksToNext, reach);
    }
}
