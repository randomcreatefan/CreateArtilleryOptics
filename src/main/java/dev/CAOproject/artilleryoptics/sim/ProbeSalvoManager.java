// Artillery Optics: hobby Minecraft 1.20.1 (Fabric) mod, addon for Create Big Cannons.
// Cannons, targets, probes and firing solutions here are in-game blocks, entities and coordinates only.
package dev.CAOproject.artilleryoptics.sim;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;

/** Per-world manager. The Fabric/CBC adapter should own one instance per ServerLevel. */
public final class ProbeSalvoManager {
    /** Highest tier magazine (Heaven's Fury, Mk VI: 30). A salvo can use the whole magazine; the fan spacing narrows as it grows. */
    public static final int MAX_PROBES_PER_MOUNT = 30;
    private static final double MAX_ELEVATION_SPREAD_DEGREES = 6.0;
    /** How many salvos' results a mount keeps. A new salvo no longer wipes the earlier ones; only the oldest beyond this is dropped. */
    public static final int MAX_SALVOS_KEPT = 3;

    public enum LaunchResult { LAUNCHED, INVALID_COUNT, COOLDOWN, ACTIVE_LIMIT }

    private static final class MountState {
        private final List<ProbeFlight> probes = new ArrayList<>();
        private long nextLaunchTick;
        private SalvoInfo salvo;
        private final List<SalvoInfo> salvos = new ArrayList<>();
        private long version;
    }

    /** Receives one human-readable line per salvo launch, probe finish and result expiry. Default: discard. */
    public void setEventLog(java.util.function.Consumer<String> eventLog) {
        this.eventLog = eventLog == null ? message -> { } : eventLog;
    }

    /** Where and along what bore the current salvo was launched, so results stay valid if the cannon moves. */
    public record SalvoInfo(int salvoId, Vec3d origin, Vec3d bore, long launchedAtTick) {
        /** Heading tolerance, degrees, within which two salvos' paths may share one side view. */
        public static final double SAME_FRAME_DEGREES = 2.0;
        /** Muzzle distance, blocks, within which two salvos' paths may share one side view. */
        public static final double SAME_FRAME_BLOCKS = 4.0;

        /**
         * True when this salvo was fired from (nearly) the same muzzle along (nearly) the same heading as {@code other}, so
         * both can be drawn in the same vertical plane without misrepresenting either.
         */
        public boolean sameFrameAs(SalvoInfo other) {
            double ha = Math.hypot(bore.x(), bore.z());
            double hb = Math.hypot(other.bore().x(), other.bore().z());
            if (ha < 1.0e-9 || hb < 1.0e-9) return false;
            double cos = (bore.x() * other.bore().x() + bore.z() * other.bore().z()) / (ha * hb);
            double degrees = Math.toDegrees(Math.acos(Math.max(-1.0, Math.min(1.0, cos))));
            return degrees <= SAME_FRAME_DEGREES && origin.distanceTo(other.origin()) <= SAME_FRAME_BLOCKS;
        }
    }

    private final ProbeSettings settings;
    private final Map<String, MountState> mounts = new HashMap<>();
    private java.util.function.Consumer<String> eventLog = message -> { };
    private int nextProbeId = 1;
    private int nextSalvoId = 1;
    private long versionCounter;

    public ProbeSalvoManager(ProbeSettings settings) {
        this.settings = settings;
    }

    /**
     * Launches 1-5 deterministic trajectories around the current bore elevation.
     * A five-probe salvo uses offsets -6, -3, 0, +3 and +6 degrees.
     */
    public LaunchResult launchSalvo(ProbeInput input, int requestedCount, long worldTick) {
        if (requestedCount < 1 || requestedCount > MAX_PROBES_PER_MOUNT) {
            return LaunchResult.INVALID_COUNT;
        }
        Vec3d forward = input.boreDirection().normalize();
        if (forward.lengthSquared() < 1.0e-12) return LaunchResult.INVALID_COUNT;

        MountState state = mounts.computeIfAbsent(input.mountKey(), ignored -> new MountState());
        if (pruneFinished(input.mountKey(), state, worldTick)) state.version = ++versionCounter;
        long active = state.probes.stream().filter(ProbeFlight::active).count();
        if (worldTick < state.nextLaunchTick) return LaunchResult.COOLDOWN;
        if (active + requestedCount > MAX_PROBES_PER_MOUNT) return LaunchResult.ACTIVE_LIMIT;

        // A new salvo replaces the previous results from this mount.
        beginSalvo(state, input, forward, requestedCount, "probes", worldTick);

        Vec3d right = Vec3d.UP.cross(forward).normalize();
        if (right.lengthSquared() < 1.0e-12) right = new Vec3d(1, 0, 0);
        for (int i = 0; i < requestedCount; i++) {
            double offset = requestedCount == 1 ? 0.0
                : -MAX_ELEVATION_SPREAD_DEGREES
                    + (2.0 * MAX_ELEVATION_SPREAD_DEGREES * i / (requestedCount - 1));
            // Positive offset means higher elevation; right-hand rotation around right is negative.
            Vec3d direction = forward.rotateAround(right, -Math.toRadians(offset)).normalize();
            ProbeFlight fanProbe = new ProbeFlight(nextProbeId++, input.muzzlePosition(),
                direction.multiply(input.chargePowerAsLaunchSpeed()), input.ballisticProfile(), settings);
            fanProbe.setSalvoId(state.salvo.salvoId());
            state.probes.add(fanProbe);
        }
        state.nextLaunchTick = worldTick + settings.cooldownTicks();
        state.version = ++versionCounter;
        return LaunchResult.LAUNCHED;
    }

    /**
     * Launches one probe per given elevation, each tagged with its range band. Elevations are absolute (degrees above the
     * horizon) along the horizontal heading of the bore, at the cannon's launch speed. Same replacement, limit and
     * logging rules as {@link #launchSalvo}.
     */
    public LaunchResult launchPlanned(ProbeInput input, double[] elevationsDegrees, int[] bands, long worldTick) {
        return launchPlanned(input, elevationsDegrees, bands, null, worldTick);
    }

    /** As above, also recording each probe's intended range so landings can be compared with it in the log. */
    public LaunchResult launchPlanned(ProbeInput input, double[] elevationsDegrees, int[] bands, double[] targetRanges,
                                      long worldTick) {
        int count = elevationsDegrees.length;
        if (targetRanges != null && targetRanges.length != count) return LaunchResult.INVALID_COUNT;
        if (count < 1 || count > MAX_PROBES_PER_MOUNT || bands.length != count) return LaunchResult.INVALID_COUNT;
        double horizontal = Math.hypot(input.boreDirection().x(), input.boreDirection().z());
        if (horizontal < 1.0e-6) return LaunchResult.INVALID_COUNT;
        double hx = input.boreDirection().x() / horizontal;
        double hz = input.boreDirection().z() / horizontal;

        MountState state = mounts.computeIfAbsent(input.mountKey(), ignored -> new MountState());
        if (pruneFinished(input.mountKey(), state, worldTick)) state.version = ++versionCounter;
        long active = state.probes.stream().filter(ProbeFlight::active).count();
        if (worldTick < state.nextLaunchTick) return LaunchResult.COOLDOWN;
        if (active + count > MAX_PROBES_PER_MOUNT) return LaunchResult.ACTIVE_LIMIT;

        beginSalvo(state, input, input.boreDirection().normalize(), count, "banded probes", worldTick);

        for (int i = 0; i < count; i++) {
            double e = Math.toRadians(elevationsDegrees[i]);
            Vec3d direction = new Vec3d(hx * Math.cos(e), Math.sin(e), hz * Math.cos(e));
            ProbeFlight probe = new ProbeFlight(nextProbeId++, input.muzzlePosition(),
                direction.multiply(input.chargePowerAsLaunchSpeed()), input.ballisticProfile(), settings);
            probe.setBand(bands[i]);
            probe.setSalvoId(state.salvo.salvoId());
            if (targetRanges != null) probe.setTargetRange(targetRanges[i]);
            state.probes.add(probe);
        }
        state.nextLaunchTick = worldTick + settings.cooldownTicks();
        state.version = ++versionCounter;
        return LaunchResult.LAUNCHED;
    }

    /**
     * Registers a new salvo on a mount. Earlier results are kept (up to {@link #MAX_SALVOS_KEPT} salvos per mount); only the
     * oldest salvo beyond that is dropped, together with its probes.
     */
    private void beginSalvo(MountState state, ProbeInput input, Vec3d bore, int count, String kind, long worldTick) {
        SalvoInfo info = new SalvoInfo(nextSalvoId++, input.muzzlePosition(), bore, worldTick);
        state.salvo = info;
        state.salvos.add(info);
        int dropped = 0;
        while (state.salvos.size() > MAX_SALVOS_KEPT) {
            int oldId = state.salvos.remove(0).salvoId();
            int before = state.probes.size();
            state.probes.removeIf(probe -> probe.salvoId() == oldId);
            dropped += before - state.probes.size();
        }
        eventLog.accept(String.format("salvo #%d launched on %s: %d %s, %d earlier probe(s) kept, %d dropped, world tick %d",
            info.salvoId(), input.mountKey(), count, kind, state.probes.size(), dropped, worldTick));
    }

    public void tick(ProbeWorld world, long worldTick) {
        for (Map.Entry<String, MountState> entry : mounts.entrySet()) {
            String key = entry.getKey();
            MountState state = entry.getValue();
            List<ProbeFlight> flyingBefore = state.probes.stream().filter(ProbeFlight::active).toList();
            for (ProbeFlight probe : state.probes) probe.tick(world, worldTick);
            boolean finishedSome = false;
            for (ProbeFlight probe : flyingBefore) {
                if (probe.active()) continue;
                finishedSome = true;
                eventLog.accept(String.format("probe #%d on %s finished: %s, launch %+.1f deg, age %d ticks, travelled %.1f blocks%s",
                    probe.id(), key, probe.status(), probe.launchElevationDegrees(), probe.ageTicks(),
                    probe.distanceTravelled(), landingDetail(state, probe)));
            }
            boolean pruned = pruneFinished(key, state, worldTick);
            if (finishedSome || pruned) state.version = ++versionCounter;
        }
        mounts.entrySet().removeIf(entry -> entry.getValue().probes.isEmpty()
            && worldTick >= entry.getValue().nextLaunchTick);
    }

    /**
     * For banded probes: the band, the intended range, and where the probe actually stopped, measured as horizontal
     * distance from the salvo's muzzle along its heading. The error is landed minus intended: a landing short or long of
     * the level-ground plan is expected when the terrain is higher or lower than the muzzle.
     */
    private static String landingDetail(MountState state, ProbeFlight probe) {
        SalvoInfo own = state.salvo;
        for (SalvoInfo candidate : state.salvos) if (candidate.salvoId() == probe.salvoId()) own = candidate;
        if (probe.band() < 0 || own == null) return "";
        Vec3d origin = own.origin();
        double hx = own.bore().x();
        double hz = own.bore().z();
        double hl = Math.hypot(hx, hz);
        if (hl < 1.0e-9) return "";
        hx /= hl;
        hz /= hl;
        Vec3d p = probe.position();
        double landed = (p.x() - origin.x()) * hx + (p.z() - origin.z()) * hz;
        double target = probe.targetRange();
        return String.format(", band=%d target=%.1f landed=%.1f error=%+.1f at (%.2f, %.2f, %.2f)",
            probe.band(), target, landed, landed - target, p.x(), p.y(), p.z());
    }

    private boolean pruneFinished(String mountKey, MountState state, long worldTick) {
        List<Integer> expired = new ArrayList<>();
        Iterator<ProbeFlight> iterator = state.probes.iterator();
        while (iterator.hasNext()) {
            ProbeFlight probe = iterator.next();
            if (!probe.active() && probe.finishedAtTick() >= 0
                && worldTick - probe.finishedAtTick() > settings.resultRetentionTicks()) {
                iterator.remove();
                expired.add(probe.id());
            }
        }
        if (!expired.isEmpty()) {
            eventLog.accept(String.format("results expired on %s: probes %s removed after the %d s retention, world tick %d",
                mountKey, expired, settings.resultRetentionTicks() / 20, worldTick));
        }
        return !expired.isEmpty();
    }

    /**
     * Changes whenever the visible results for this mount change (launch, a probe finishing, expiry). 0 when the
     * mount has no state. Values only ever increase across the manager, so a cleared-then-relaunched mount never
     * repeats a version.
     */
    public long version(String mountKey) {
        MountState state = mounts.get(mountKey);
        return state == null ? 0 : state.version;
    }

    /** Mount keys that currently have state (read-only snapshot). Added for M3's external observer. */
    public java.util.Set<String> mountKeys() {
        return java.util.Set.copyOf(mounts.keySet());
    }

    /** The salvo whose probes are currently held for this mount, or null when there are none. */
    public SalvoInfo salvo(String mountKey) {
        MountState state = mounts.get(mountKey);
        return state == null || state.probes.isEmpty() ? null : state.salvo;
    }

    /** The salvos whose probes this mount still holds, oldest first (at most {@link #MAX_SALVOS_KEPT}). */
    public List<SalvoInfo> salvos(String mountKey) {
        MountState state = mounts.get(mountKey);
        return state == null ? List.of() : List.copyOf(state.salvos);
    }

    public int activeCount(String mountKey) {
        MountState state = mounts.get(mountKey);
        if (state == null) return 0;
        return (int) state.probes.stream().filter(ProbeFlight::active).count();
    }

    public int cooldownRemaining(String mountKey, long worldTick) {
        MountState state = mounts.get(mountKey);
        if (state == null) return 0;
        return (int) Math.max(0, state.nextLaunchTick - worldTick);
    }

    public List<ProbeFlight> probes(String mountKey) {
        MountState state = mounts.get(mountKey);
        return state == null ? List.of() : Collections.unmodifiableList(state.probes);
    }

    public List<ProbeObservation> observations(String mountKey) {
        MountState state = mounts.get(mountKey);
        if (state == null) return List.of();
        List<ProbeObservation> all = new ArrayList<>();
        for (ProbeFlight probe : state.probes) all.addAll(probe.observations());
        return Collections.unmodifiableList(all);
    }
}
