// Artillery Optics: hobby Minecraft 1.20.1 (Fabric) mod, addon for Create Big Cannons.
// Cannons, targets, probes and firing solutions here are in-game blocks, entities and coordinates only.
package dev.CAOproject.artilleryoptics.sight;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import net.minecraft.network.PacketByteBuf;

/** Server to client: the held Designator's tier and the step cost of every tier, for the upgrade screen. */
public record UpgradeInfo(int currentTier, List<Map<String, Integer>> stepCosts) {
    public void write(PacketByteBuf buf) {
        buf.writeVarInt(currentTier);
        buf.writeVarInt(stepCosts.size());
        for (Map<String, Integer> step : stepCosts) {
            buf.writeVarInt(step.size());
            step.forEach((item, count) -> {
                buf.writeString(item, 128);
                buf.writeVarInt(count);
            });
        }
    }

    public static UpgradeInfo read(PacketByteBuf buf) {
        int tier = buf.readVarInt();
        int tiers = Math.min(buf.readVarInt(), 16);
        List<Map<String, Integer>> steps = new ArrayList<>();
        for (int i = 0; i < tiers; i++) {
            int entries = Math.min(buf.readVarInt(), 64);
            Map<String, Integer> step = new LinkedHashMap<>();
            for (int e = 0; e < entries; e++) step.put(buf.readString(128), buf.readVarInt());
            steps.add(step);
        }
        return new UpgradeInfo(tier, steps);
    }
}
