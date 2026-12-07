// Artillery Optics: hobby Minecraft 1.20.1 (Fabric) mod, addon for Create Big Cannons.
// Cannons, targets, probes and firing solutions here are in-game blocks, entities and coordinates only.
package dev.CAOproject.artilleryoptics.history.mc;

import java.util.HashMap;
import java.util.Map;

import dev.CAOproject.artilleryoptics.history.HistoryCell;
import dev.CAOproject.artilleryoptics.history.IntelligenceHistory;
import dev.CAOproject.artilleryoptics.history.Provenance;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.nbt.NbtElement;
import net.minecraft.nbt.NbtList;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.PersistentState;

/**
 * Intelligence history of every Coordinator (by Coordinator id), saved with the world. Each cell is stored as sparse int pairs
 * (local index, encoded value); the oldest retained version has no reverse diff. NOT compiled or tested through Loom yet.
 */
public final class HistoryStore extends PersistentState {
    private static final String ID = "artillery_optics_history";

    private final Map<String, IntelligenceHistory> histories = new HashMap<>();

    public static HistoryStore get(MinecraftServer server) {
        return server.getOverworld().getPersistentStateManager().getOrCreate(HistoryStore::fromNbt, HistoryStore::new, ID);
    }

    /** History key: terrain is kept per Coordinator and per dimension, since cells are only x and z. */
    public static String key(String coordinatorId, String dimension) { return coordinatorId + "|" + dimension; }

    public IntelligenceHistory history(String coordinatorId) {
        return histories.computeIfAbsent(coordinatorId, id -> new IntelligenceHistory());
    }

    /** The history if the Coordinator has one; never creates it. */
    public IntelligenceHistory existing(String coordinatorId) { return histories.get(coordinatorId); }

    private static int[] pack(Map<Integer, Integer> map) {
        int[] pairs = new int[map.size() * 2];
        int i = 0;
        for (Map.Entry<Integer, Integer> e : map.entrySet()) {
            pairs[i++] = e.getKey();
            pairs[i++] = e.getValue();
        }
        return pairs;
    }

    private static Map<Integer, Integer> unpack(int[] pairs) {
        Map<Integer, Integer> map = new HashMap<>();
        for (int i = 0; i + 1 < pairs.length; i += 2) map.put(pairs[i], pairs[i + 1]);
        return map;
    }

    public static HistoryStore fromNbt(NbtCompound root) {
        HistoryStore store = new HistoryStore();
        Provenance[] provenances = Provenance.values();
        NbtList list = root.getList("Histories", NbtElement.COMPOUND_TYPE);
        for (int i = 0; i < list.size(); i++) {
            NbtCompound h = list.getCompound(i);
            IntelligenceHistory history = store.history(h.getString("Coordinator"));
            NbtList cells = h.getList("Cells", NbtElement.COMPOUND_TYPE);
            for (int c = 0; c < cells.size(); c++) {
                NbtCompound cn = cells.getCompound(c);
                HistoryCell cell = new HistoryCell(cn.getInt("CellX"), cn.getInt("CellZ"));
                cell.latest().putAll(unpack(cn.getIntArray("Latest")));
                cell.setLastTouchedTick(cn.getLong("Touched"));
                NbtList versions = cn.getList("Versions", NbtElement.COMPOUND_TYPE);
                int highest = 0;
                for (int v = 0; v < versions.size(); v++) {
                    NbtCompound vn = versions.getCompound(v);
                    int p = Math.max(0, Math.min(vn.getInt("Provenance"), provenances.length - 1));
                    cell.versions().add(new HistoryCell.Version(vn.getInt("Number"), vn.getLong("Tick"), provenances[p],
                        vn.getString("Source"), vn.getBoolean("HasUndo") ? unpack(vn.getIntArray("Undo")) : null,
                        vn.getInt("Changed"), vn.getInt("Refined"), vn.getBoolean("Discrepancy"),
                        vn.getInt("Corroborations"), vn.getLong("Confirmed")));
                    highest = Math.max(highest, vn.getInt("Number"));
                }
                cell.setNextVersion(Math.max(cn.getInt("NextVersion"), highest + 1));
                history.restore(cell);
            }
        }
        return store;
    }

    @Override
    public NbtCompound writeNbt(NbtCompound root) {
        NbtList list = new NbtList();
        for (Map.Entry<String, IntelligenceHistory> entry : histories.entrySet()) {
            NbtCompound h = new NbtCompound();
            h.putString("Coordinator", entry.getKey());
            NbtList cells = new NbtList();
            for (HistoryCell cell : entry.getValue().cells()) {
                NbtCompound cn = new NbtCompound();
                cn.putInt("CellX", cell.cellX());
                cn.putInt("CellZ", cell.cellZ());
                cn.putLong("Touched", cell.lastTouchedTick());
                cn.putInt("NextVersion", cell.nextVersion());
                cn.putIntArray("Latest", pack(cell.latest()));
                NbtList versions = new NbtList();
                for (HistoryCell.Version v : cell.versions()) {
                    NbtCompound vn = new NbtCompound();
                    vn.putInt("Number", v.number());
                    vn.putLong("Tick", v.tick());
                    vn.putInt("Provenance", v.provenance().ordinal());
                    vn.putString("Source", v.source());
                    vn.putInt("Changed", v.changedColumns());
                    vn.putInt("Refined", v.refinedColumns());
                    vn.putBoolean("Discrepancy", v.discrepancy());
                    vn.putInt("Corroborations", v.corroborations());
                    vn.putLong("Confirmed", v.lastConfirmedTick());
                    vn.putBoolean("HasUndo", v.undo() != null);
                    if (v.undo() != null) vn.putIntArray("Undo", pack(v.undo()));
                    versions.add(vn);
                }
                cn.put("Versions", versions);
                cells.add(cn);
            }
            h.put("Cells", cells);
            list.add(h);
        }
        root.put("Histories", list);
        return root;
    }
}
