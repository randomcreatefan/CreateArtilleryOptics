// Artillery Optics: hobby Minecraft 1.20.1 (Fabric) mod, addon for Create Big Cannons.
// Cannons, targets, probes and firing solutions here are in-game blocks, entities and coordinates only.
package dev.CAOproject.artilleryoptics.coordinator.mc;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.network.PacketByteBuf;

/**
 * The rotation orders currently running on a Coordinator's cannons, for the map. Small on purpose: it is requested every half
 * second or so and carries only the cannons that have an order. {@code bearingError} and {@code elevationError} are the degrees
 * still to turn (target minus current, NaN before the first tick of the order); {@code state} is a RotationReadout constant.
 * NOT compiled or tested through Loom yet.
 */
public record OrderStatus(int x, int y, int z, int generation, double targetX, double targetY, double targetZ, boolean high,
                          boolean fireOnArrival, float bearingError, float elevationError, int state) {
    private static final int MAX = 1024;

    public static void write(PacketByteBuf buf, List<OrderStatus> list) {
        buf.writeVarInt(list.size());
        for (OrderStatus o : list) {
            buf.writeInt(o.x);
            buf.writeInt(o.y);
            buf.writeInt(o.z);
            buf.writeVarInt(o.generation);
            buf.writeDouble(o.targetX);
            buf.writeDouble(o.targetY);
            buf.writeDouble(o.targetZ);
            buf.writeBoolean(o.high);
            buf.writeBoolean(o.fireOnArrival);
            buf.writeFloat(o.bearingError);
            buf.writeFloat(o.elevationError);
            buf.writeByte(o.state);
        }
    }

    public static List<OrderStatus> read(PacketByteBuf buf) {
        int n = Math.min(buf.readVarInt(), MAX);
        List<OrderStatus> out = new ArrayList<>();
        for (int i = 0; i < n; i++) {
            out.add(new OrderStatus(buf.readInt(), buf.readInt(), buf.readInt(), buf.readVarInt(), buf.readDouble(), buf.readDouble(),
                buf.readDouble(), buf.readBoolean(), buf.readBoolean(), buf.readFloat(), buf.readFloat(), buf.readByte()));
        }
        return out;
    }

    public String key() { return key(x, y, z, generation); }

    public static String key(int x, int y, int z, int generation) { return x + "," + y + "," + z + "," + generation; }
}
