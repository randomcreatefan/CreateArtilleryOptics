// Artillery Optics: hobby Minecraft 1.20.1 (Fabric) mod, addon for Create Big Cannons.
// Cannons, targets, probes and firing solutions here are in-game blocks, entities and coordinates only.
package dev.CAOproject.artilleryoptics.recon.mc;

import dev.CAOproject.artilleryoptics.coordinator.mc.CoordinatorNetworking;
import dev.CAOproject.artilleryoptics.coordinator.mc.MapData;
import dev.CAOproject.artilleryoptics.coordinator.mc.RadarIntel;
import dev.CAOproject.artilleryoptics.recon.GridCodec;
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
    private static volatile TerrainMap intel = new TerrainMap();
    private static volatile List<MapData.Marker> markers = List.of();
    private static volatile long intelVersion;
    private static volatile boolean intelActive;

    private ReconClient() {}

    public static ReconView view() { return view; }

    /** Merged column grids of the held Designator's cannon, for the radar and the slice. Never null. */
    public static TerrainMap terrain() { return terrain; }

    /** Changes every time the terrain map is replaced, so drawing code can cache what it derives from it. */
    public static long terrainVersion() { return terrainVersion; }

    /** What the Coordinators this cannon is registered on know about the ground, for the radar. Never null; empty when there is none. */
    public static TerrainMap intel() { return intel; }

    /** Live Spotter deployments of those Coordinators, for the radar. */
    public static List<MapData.Marker> markers() { return markers; }

    /** True while the readback holds any cell or marker. */
    public static boolean intelActive() { return intelActive; }

    /** Changes every time the readback is replaced or cleared. */
    public static long intelVersion() { return intelVersion; }

    private static TerrainMap intelMap(RadarIntel received) {
        TerrainMap map = new TerrainMap();
        for (MapData.Cell cell : received.cells()) {
            for (int i = 0; i + 1 < cell.pairs().length; i += 2) {
                int local = cell.pairs()[i];
                map.addColumn(cell.cellX() * 100 + local / 100, cell.cellZ() * 100 + local % 100, GridCodec.decode(cell.pairs()[i + 1]), cell.tick());
            }
        }
        return map;
    }

    public static void init() {
        ClientPlayNetworking.registerGlobalReceiver(CoordinatorNetworking.RADAR_INTEL, (client, handler, buf, responseSender) -> {
            RadarIntel received = RadarIntel.read(buf);
            client.execute(() -> {
                intel = intelMap(received);
                markers = received.markers();
                intelActive = !received.cells().isEmpty() || !received.markers().isEmpty();
                intelVersion++;
            });
        });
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
                if (!markers.isEmpty() || intelVersion != -1) {
                    intel = new TerrainMap();
                    markers = List.of();
                    intelActive = false;
                    intelVersion = -1;
                }
                if (terrainVersion != -1) {
                    terrain = new TerrainMap();
                    terrainVersion = -1;
                }
            } else {
                if (terrainVersion == -1) terrainVersion = 0;
                if (intelVersion == -1) intelVersion = 0;
            }
        });
    }
}
