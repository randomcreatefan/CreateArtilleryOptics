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

    public static void init() {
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
