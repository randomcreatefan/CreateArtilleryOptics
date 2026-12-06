package dev.CAOproject.artilleryoptics.designator;

/**
 * A player's probe magazine. Pure state and arithmetic so it can be tested without Minecraft; the server layer
 * persists the four fields and feeds in the world tick.
 *
 * Rules (from the project design):
 * - capacity comes from the active Designator, recharge progress belongs to the player;
 * - one probe recharges every 30 s / capacity, so an empty magazine always refills in 30 s;
 * - recharge keeps running whether or not a Designator is held (the caller just keeps calling advanceTo);
 * - switching to a higher capacity grants nothing; switching to a lower one discards the excess at once and the
 *   discarded probes never come back;
 * - partial recharge progress is kept as a fraction of one probe, so it carries over to the new rate;
 * - no progress accrues while the magazine is full.
 */
public final class ProbeMagazine {
    /** One probe is {@code UNITS_PER_PROBE} progress units; each tick adds {@code capacity} units, so a refill takes 600 ticks. */
    public static final long UNITS_PER_PROBE = DesignatorTier.FULL_REFILL_TICKS;

    private int capacity;
    private int probes;
    /** Progress toward the next probe in exact integer units (0 inclusive, UNITS_PER_PROBE exclusive). */
    private long progressUnits;
    private long lastTick;

    public ProbeMagazine(int capacity, int probes, double progress, long lastTick) {
        this(capacity, probes, Math.round(progress * UNITS_PER_PROBE), lastTick);
    }

    public ProbeMagazine(int capacity, int probes, long progressUnits, long lastTick) {
        if (capacity < 1) throw new IllegalArgumentException("capacity must be positive");
        this.capacity = capacity;
        this.probes = Math.max(0, Math.min(probes, capacity));
        this.progressUnits = this.probes >= capacity ? 0 : Math.max(0, Math.min(progressUnits, UNITS_PER_PROBE - 1));
        this.lastTick = lastTick;
    }

    public static ProbeMagazine full(int capacity, long nowTick) {
        return new ProbeMagazine(capacity, capacity, 0L, nowTick);
    }

    public int capacity() { return capacity; }
    public int probes() { return probes; }
    /** Fraction of the next probe already recharged, 0 to just under 1. */
    public double progress() { return progressUnits / (double) UNITS_PER_PROBE; }
    /** Exact progress, for persistence. */
    public long progressUnits() { return progressUnits; }
    public long lastTick() { return lastTick; }

    /** Applies recharge for the ticks elapsed since the last update. Safe to call as often as needed. */
    public void advanceTo(long nowTick) {
        long elapsed = nowTick - lastTick;
        lastTick = nowTick;
        if (probes >= capacity) {
            progressUnits = 0;
            return;
        }
        if (elapsed <= 0) return;
        long total = progressUnits + elapsed * capacity;
        long gained = total / UNITS_PER_PROBE;
        progressUnits = total % UNITS_PER_PROBE;
        probes = (int) Math.min((long) capacity, probes + gained);
        if (probes >= capacity) progressUnits = 0;
    }

    /** Changes capacity after settling recharge at the old rate. Never grants probes; may discard some. */
    public void setCapacity(int newCapacity, long nowTick) {
        if (newCapacity < 1) throw new IllegalArgumentException("capacity must be positive");
        advanceTo(nowTick);
        capacity = newCapacity;
        if (probes >= capacity) {
            probes = capacity;
            progressUnits = 0;
        }
    }

    /** Spends probes if enough are available. Returns false and changes nothing otherwise. */
    public boolean tryConsume(int count, long nowTick) {
        if (count < 1) throw new IllegalArgumentException("count must be positive");
        advanceTo(nowTick);
        if (probes < count) return false;
        probes -= count;
        return true;
    }

    /** Ticks until the next probe is ready, 0 if the magazine is already full. */
    public double ticksUntilNextProbe() {
        if (probes >= capacity) return 0.0;
        return (UNITS_PER_PROBE - progressUnits) / (double) capacity;
    }

    /** Ticks until the magazine is full. */
    public double ticksUntilFull() {
        if (probes >= capacity) return 0.0;
        return ticksUntilNextProbe() + (capacity - probes - 1) * (UNITS_PER_PROBE / (double) capacity);
    }
}
