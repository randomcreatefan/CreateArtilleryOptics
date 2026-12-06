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
