// Artillery Optics: hobby Minecraft 1.20.1 (Fabric) mod, addon for Create Big Cannons.
// Cannons, targets, probes and firing solutions here are in-game blocks, entities and coordinates only.
package dev.CAOproject.artilleryoptics.recon.mc;

import dev.CAOproject.artilleryoptics.recon.TerrainMap;
import dev.CAOproject.artilleryoptics.sight.SightLink;
import java.util.List;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;

/** Client-side holder for the latest {@link ReconView}. Display only. NOT compiled or tested through Loom yet. */
public final class ReconClient {
    private static volatile ReconView view = ReconView.EMPTY;
    private static volatile TerrainMap terrain = new TerrainMap();
    private static volatile long terrainVersion;

    private ReconClient() {}

    public static ReconView view() { return view; }

    /** Merged column grids of the held Designator's cannon, for the radar and the slice. Never null. */
    public static TerrainMap terrain() { return terrain; }

    /** Changes every time the terrain map is replaced, so drawing code can cache what it derives from it. */
    public static long terrainVersion() { return terrainVersion; }

    public static void init() {
        ClientPlayNetworking.registerGlobalReceiver(ReconService.RESULTS, (client, handler, buf, responseSender) -> {
            ReconView received = ReconView.read(buf);
            client.execute(() -> view = received);
        });
        ClientPlayNetworking.registerGlobalReceiver(ReconService.GRIDS, (client, handler, buf, responseSender) -> {
            List<ReconGrids.Entry> entries = ReconGrids.read(buf);
            client.execute(() -> {
                terrain = ReconGrids.toMap(entries);
                terrainVersion++;
            });
        });
        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            if (client.player == null || SightLink.held(client.player) == null) {
                view = ReconView.EMPTY;
                if (terrainVersion != -1) {
                    terrain = new TerrainMap();
                    terrainVersion = -1;
                }
            } else if (terrainVersion == -1) {
                terrainVersion = 0;
            }
        });
    }
}
