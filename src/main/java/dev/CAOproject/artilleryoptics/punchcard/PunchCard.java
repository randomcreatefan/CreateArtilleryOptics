// Artillery Optics: hobby Minecraft 1.20.1 (Fabric) mod, addon for Create Big Cannons.
// Cannons, targets, probes and firing solutions here are in-game blocks, entities and coordinates only.
package dev.CAOproject.artilleryoptics.punchcard;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import dev.CAOproject.artilleryoptics.identity.CannonIdentity;

/**
 * A punch card: a saved plan, nothing more. It is a record, not a capability: it carries no player, owner or permission, so loading
 * one grants nothing, and whoever uses it must still be authorized on a Coordinator and every cannon is re-verified at use time.
 * Cards are optional; nothing in the mod requires one.
 *
 * Contents (interpretation to confirm, see docs/M11-PUNCHCARDS.md): the cannons of a volley, a target for each, the branch (LOW or
 * HIGH elevation) and how the volley is timed. At most one entry per cannon mount, since a volley never orders two firings from one
 * cannon. Pure, no Minecraft classes.
 */
public record PunchCard(int schema, String name, String createdUtc, Timing timing, List<Entry> entries) {
    public static final int SCHEMA = 1;
    public static final int MAX_ENTRIES = 256;
    public static final int MAX_NAME = 48;
    public static final double MAX_COORDINATE = 30_000_000.0;

    public enum Timing { SIMULTANEOUS_FIRE, SYNCHRONIZED_IMPACT }

    public enum Branch { LOW, HIGH }

    /** One cannon, one target point (world coordinates), and which of the two elevations to use. */
    public record Entry(CannonIdentity cannon, double x, double y, double z, Branch branch) {}

    /** Every reason this card cannot be used; empty when it is valid. Checked on creation by callers and again on every load. */
    public List<String> problems() {
        List<String> out = new ArrayList<>();
        if (schema != SCHEMA) out.add("unsupported schema " + schema + " (this build reads " + SCHEMA + ")");
        if (name == null || name.isBlank()) out.add("name is empty");
        else if (name.length() > MAX_NAME) out.add("name is longer than " + MAX_NAME + " characters");
        if (createdUtc == null || createdUtc.isBlank()) out.add("created time is missing");
        if (timing == null) out.add("timing is missing");
        if (entries == null) {
            out.add("entries are missing");
            return out;
        }
        if (entries.isEmpty()) out.add("a card needs at least one entry");
        if (entries.size() > MAX_ENTRIES) out.add("more than " + MAX_ENTRIES + " entries");
        Set<String> mounts = new HashSet<>();
        for (int i = 0; i < entries.size(); i++) {
            Entry e = entries.get(i);
            String at = "entry " + (i + 1);
            if (e == null || e.cannon() == null || e.branch() == null) {
                out.add(at + " is incomplete");
                continue;
            }
            CannonIdentity c = e.cannon();
            if (c.dimension() == null || c.dimension().isBlank()) out.add(at + ": cannon dimension is missing");
            if (c.generation() < 1) out.add(at + ": cannon generation must be at least 1");
            for (double v : new double[] {e.x(), e.y(), e.z()}) {
                if (!Double.isFinite(v) || Math.abs(v) > MAX_COORDINATE) {
                    out.add(at + ": target coordinate is not a sane number");
                    break;
                }
            }
            if (!mounts.add(c.dimension() + "|" + c.x() + "|" + c.y() + "|" + c.z())) {
                out.add(at + ": that cannon mount is already on the card (one firing per cannon)");
            }
        }
        return out;
    }
}
