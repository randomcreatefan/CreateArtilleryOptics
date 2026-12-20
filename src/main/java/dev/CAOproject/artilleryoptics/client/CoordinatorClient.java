// Artillery Optics: hobby Minecraft 1.20.1 (Fabric) mod, addon for Create Big Cannons.
// Cannons, targets, probes and firing solutions here are in-game blocks, entities and coordinates only.
package dev.CAOproject.artilleryoptics.client;

import dev.CAOproject.artilleryoptics.coordinator.mc.CoordinatorNetworking;
import dev.CAOproject.artilleryoptics.coordinator.mc.MapData;
import dev.CAOproject.artilleryoptics.item.CoordinatorItem;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.networking.v1.PacketByteBufs;

/** Client wiring of the Coordinator map: using the item asks the server for the data; the answer opens or refreshes the screen. NOT compiled or tested through Loom yet. */
public final class CoordinatorClient {
    private CoordinatorClient() {}

    public static void requestMap() {
        ClientPlayNetworking.send(CoordinatorNetworking.OPEN_MAP, PacketByteBufs.create());
    }

    public static void pickTarget(int x, int z) {
        var buf = PacketByteBufs.create();
        buf.writeInt(x);
        buf.writeInt(z);
        ClientPlayNetworking.send(CoordinatorNetworking.TARGET_PICK, buf);
    }

    /**
     * The map's FIRE button: mode is {@link CoordinatorNetworking#FIRE_NOW} or {@link CoordinatorNetworking#FIRE_AT_PICK} (which
     * also sends the picked column). {@code coverAccepted} says the operator pressed AIM + FIRE again after the server's cover
     * prompt; the server only honours it for FIRE_AT_PICK.
     */
    public static void requestFire(byte mode, MapData.Cannon cannon, int targetX, int targetZ, boolean coverAccepted) {
        var buf = PacketByteBufs.create();
        buf.writeByte(mode);
        buf.writeInt(cannon.x());
        buf.writeInt(cannon.y());
        buf.writeInt(cannon.z());
        buf.writeVarInt(cannon.generation());
        if (mode == CoordinatorNetworking.FIRE_AT_PICK) {
            buf.writeInt(targetX);
            buf.writeInt(targetZ);
        }
        buf.writeBoolean(coverAccepted);
        ClientPlayNetworking.send(CoordinatorNetworking.FIRE_REQUEST, buf);
    }

    /** The map's VOLLEY button: {@code action} is one of CoordinatorNetworking.VOLLEY_*; cannons are x, y, z, generation. */
    public static void requestVolley(byte action, java.util.List<int[]> cannons, int targetX, int targetZ) {
        var buf = PacketByteBufs.create();
        buf.writeByte(action);
        if (action != CoordinatorNetworking.VOLLEY_STOP) {
            buf.writeVarInt(cannons.size());
            for (int[] c : cannons) {
                buf.writeInt(c[0]);
                buf.writeInt(c[1]);
                buf.writeInt(c[2]);
                buf.writeVarInt(c[3]);
            }
            buf.writeInt(targetX);
            buf.writeInt(targetZ);
        }
        ClientPlayNetworking.send(CoordinatorNetworking.VOLLEY_REQUEST, buf);
    }

    public static void requestOrders() {
        ClientPlayNetworking.send(CoordinatorNetworking.ORDER_STATUS_REQUEST, PacketByteBufs.create());
    }

    public static void init() {
        ClientPlayNetworking.registerGlobalReceiver(CoordinatorNetworking.ORDER_STATUS, (client, handler, buf, responseSender) -> {
            java.util.List<dev.CAOproject.artilleryoptics.coordinator.mc.OrderStatus> orders = dev.CAOproject.artilleryoptics.coordinator.mc.OrderStatus.read(buf);
            client.execute(() -> {
                if (client.currentScreen instanceof CoordinatorMapScreen screen) screen.setOrders(orders);
            });
        });
        ClientPlayNetworking.registerGlobalReceiver(CoordinatorNetworking.FIRE_RESULT, (client, handler, buf, responseSender) -> {
            String text = buf.readString(256);
            client.execute(() -> {
                if (client.currentScreen instanceof CoordinatorMapScreen screen) screen.showStatus(text);
            });
        });
        ClientPlayNetworking.registerGlobalReceiver(CoordinatorNetworking.MAP_DATA, (client, handler, buf, responseSender) -> {
            MapData received = MapData.read(buf);
            client.execute(() -> {
                if (client.currentScreen instanceof CoordinatorMapScreen screen) screen.update(received);
                else client.setScreen(new CoordinatorMapScreen(received));
            });
        });
        CoordinatorItem.clientMapUse = player -> requestMap();
    }
}
