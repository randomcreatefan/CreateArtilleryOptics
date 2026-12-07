// Artillery Optics: hobby Minecraft 1.20.1 (Fabric) mod, addon for Create Big Cannons.
// Cannons, targets, probes and firing solutions here are in-game blocks, entities and coordinates only.
package dev.CAOproject.artilleryoptics.client;

import dev.CAOproject.artilleryoptics.item.SightItem;
import dev.CAOproject.artilleryoptics.sight.ProbeResults;
import dev.CAOproject.artilleryoptics.sight.UpgradeInfo;
import dev.CAOproject.artilleryoptics.sight.SightLink;
import dev.CAOproject.artilleryoptics.sight.SightNetworking;
import dev.CAOproject.artilleryoptics.sight.SightState;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.networking.v1.PacketByteBufs;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.InputUtil;
import org.lwjgl.glfw.GLFW;

/** Client-side holder for the latest {@link SightState} and the probe key. Display only; nothing here is authoritative. */
public final class SightClient {
    private static volatile SightState state;
    private static volatile ProbeResults results = ProbeResults.EMPTY;
    private static KeyBinding probeKey;
    private static KeyBinding targetKey;

    private SightClient() {}

    public static SightState state() { return state; }

    public static ProbeResults results() { return results; }

    public static KeyBinding probeKey() { return probeKey; }

    public static KeyBinding targetKey() { return targetKey; }

    public static void init() {
        probeKey = KeyBindingHelper.registerKeyBinding(new KeyBinding(
            "key.artillery_optics.probe", InputUtil.Type.KEYSYM, GLFW.GLFW_KEY_R, "category.artillery_optics"));

        targetKey = KeyBindingHelper.registerKeyBinding(new KeyBinding(
            "key.artillery_optics.target", InputUtil.Type.KEYSYM, GLFW.GLFW_KEY_V, "category.artillery_optics"));

        ClientPlayNetworking.registerGlobalReceiver(SightNetworking.TARGET_RESULT, (client, handler, buf, responseSender) -> {
            String id = buf.readString(32);
            int count = Math.min(buf.readVarInt(), 16);
            java.util.List<String> lines = new java.util.ArrayList<>();
            for (int i = 0; i < count; i++) lines.add(buf.readString(256));
            TargetState.Target received = new TargetState.Target(id, lines, buf.readDouble(), buf.readDouble(), buf.readDouble());
            client.execute(() -> TargetState.set(received));
        });

        ClientPlayNetworking.registerGlobalReceiver(SightNetworking.STATE, (client, handler, buf, responseSender) -> {
            SightState received = SightState.read(buf);
            client.execute(() -> state = received);
        });

        ClientPlayNetworking.registerGlobalReceiver(SightNetworking.PROBE_RESULTS, (client, handler, buf, responseSender) -> {
            ProbeResults received = ProbeResults.read(buf);
            client.execute(() -> results = received);
        });

        ClientPlayNetworking.registerGlobalReceiver(SightNetworking.UPGRADE_INFO, (client, handler, buf, responseSender) -> {
            UpgradeInfo received = UpgradeInfo.read(buf);
            client.execute(() -> {
                if (client.currentScreen instanceof UpgradeScreen screen) screen.update(received);
                else client.setScreen(new UpgradeScreen(received));
            });
        });

        // Sneak + use in the air asks the server for the upgrade screen; the server answers with the prices.
        SightItem.clientSneakUse = player ->
            ClientPlayNetworking.send(SightNetworking.OPEN_UPGRADE, PacketByteBufs.create());

        OverlayInput.init();

        SightItem.clientOverlayUse = player -> OverlayState.open(mainHandHolds(player));

        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            boolean holding = client.player != null && SightLink.held(client.player) != null;
            OverlayState.tick(client, client.player != null && mainHandHolds(client.player));
            if (!holding) { // never show stale data after putting the sight away
                state = null;
                results = ProbeResults.EMPTY;
                Rangefinder.clear();
                TargetState.clear();
            } else {
                Rangefinder.update(client);
            }
            while (targetKey.wasPressed()) {
                double[] point = Rangefinder.hit();
                if (holding && OverlayState.isOpen() && point != null) {
                    net.minecraft.network.PacketByteBuf request = PacketByteBufs.create();
                    request.writeDouble(point[0]);
                    request.writeDouble(point[1]);
                    request.writeDouble(point[2]);
                    ClientPlayNetworking.send(SightNetworking.TARGET_REQUEST, request);
                }
            }
            while (probeKey.wasPressed()) {
                if (holding) ClientPlayNetworking.send(SightNetworking.PROBE_REQUEST, PacketByteBufs.create());
            }
        });
    }

    /** The overlay belongs to the main hand: a Designator in the off hand shows the top bar but never opens it. */
    private static boolean mainHandHolds(net.minecraft.entity.player.PlayerEntity player) {
        return player.getMainHandStack().getItem() instanceof SightItem;
    }
}
