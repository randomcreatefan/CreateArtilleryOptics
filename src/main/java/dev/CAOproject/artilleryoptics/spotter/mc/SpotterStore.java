// Artillery Optics: hobby Minecraft 1.20.1 (Fabric) mod, addon for Create Big Cannons.
// Cannons, targets, probes and firing solutions here are in-game blocks, entities and coordinates only.
package dev.CAOproject.artilleryoptics.spotter.mc;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import dev.CAOproject.artilleryoptics.spotter.DeploymentMarker;
import dev.CAOproject.artilleryoptics.spotter.SpotterLog;
import dev.CAOproject.artilleryoptics.spotter.SpotterObservation;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.nbt.NbtElement;
import net.minecraft.nbt.NbtHelper;
import net.minecraft.nbt.NbtList;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.PersistentState;

/** Spotter observation logs and deployment markers per Coordinator id, saved with the world. NOT compiled or tested through Loom yet. */
public final class SpotterStore extends PersistentState {
    private static final String ID = "artillery_optics_spotters";

    private final Map<String, SpotterLog> logs = new HashMap<>();

    public static SpotterStore get(MinecraftServer server) {
        return server.getOverworld().getPersistentStateManager().getOrCreate(SpotterStore::fromNbt, SpotterStore::new, ID);
    }

    public SpotterLog log(String coordinatorId) { return logs.computeIfAbsent(coordinatorId, id -> new SpotterLog()); }

    /** The log if the Coordinator has one; never creates it. */
    public SpotterLog existing(String coordinatorId) { return logs.get(coordinatorId); }

    public static SpotterStore fromNbt(NbtCompound root) {
        SpotterStore store = new SpotterStore();
        NbtList list = root.getList("Logs", NbtElement.COMPOUND_TYPE);
        for (int i = 0; i < list.size(); i++) {
            NbtCompound l = list.getCompound(i);
            List<SpotterObservation> observations = new ArrayList<>();
            NbtList obs = l.getList("Observations", NbtElement.COMPOUND_TYPE);
            for (int o = 0; o < obs.size(); o++) {
                NbtCompound e = obs.getCompound(o);
                if (!e.contains("Player")) continue;
                observations.add(new SpotterObservation(e.getString("Spotter"), NbtHelper.toUuid(e.get("Player")), e.getString("Dimension"),
                    e.getDouble("X"), e.getDouble("Y"), e.getDouble("Z"), e.getLong("Tick"), e.getLong("Wall"),
                    e.getInt("Surface"), e.getInt("Unknown"), e.getInt("Total")));
            }
            List<DeploymentMarker> markers = new ArrayList<>();
            NbtList marks = l.getList("Markers", NbtElement.COMPOUND_TYPE);
            for (int m = 0; m < marks.size(); m++) {
                NbtCompound e = marks.getCompound(m);
                if (!e.contains("Player")) continue;
                markers.add(new DeploymentMarker(NbtHelper.toUuid(e.get("Player")), e.getString("Dimension"), e.getInt("X"), e.getInt("Y"),
                    e.getInt("Z"), e.getLong("Wall"), e.getString("Spotter"), e.getLong("ObservationTick")));
            }
            store.log(l.getString("Coordinator")).restore(observations, markers);
        }
        return store;
    }

    @Override
    public NbtCompound writeNbt(NbtCompound root) {
        NbtList list = new NbtList();
        for (Map.Entry<String, SpotterLog> entry : logs.entrySet()) {
            NbtCompound l = new NbtCompound();
            l.putString("Coordinator", entry.getKey());
            NbtList obs = new NbtList();
            for (SpotterObservation o : entry.getValue().observations()) {
                NbtCompound e = new NbtCompound();
                e.putString("Spotter", o.spotterId());
                e.put("Player", NbtHelper.fromUuid(o.player()));
                e.putString("Dimension", o.dimension());
                e.putDouble("X", o.x());
                e.putDouble("Y", o.y());
                e.putDouble("Z", o.z());
                e.putLong("Tick", o.tick());
                e.putLong("Wall", o.wallMillis());
                e.putInt("Surface", o.surfaceBlocks());
                e.putInt("Unknown", o.unknownBlocks());
                e.putInt("Total", o.totalBlocks());
                obs.add(e);
            }
            l.put("Observations", obs);
            NbtList marks = new NbtList();
            for (DeploymentMarker m : entry.getValue().storedMarkers()) {
                NbtCompound e = new NbtCompound();
                e.put("Player", NbtHelper.fromUuid(m.player()));
                e.putString("Dimension", m.dimension());
                e.putInt("X", m.x());
                e.putInt("Y", m.y());
                e.putInt("Z", m.z());
                e.putLong("Wall", m.wallMillis());
                e.putString("Spotter", m.spotterId());
                e.putLong("ObservationTick", m.observationTick());
                marks.add(e);
            }
            l.put("Markers", marks);
            list.add(l);
        }
        root.put("Logs", list);
        return root;
    }
}
