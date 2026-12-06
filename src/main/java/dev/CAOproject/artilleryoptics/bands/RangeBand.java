package dev.CAOproject.artilleryoptics.bands;

/** The five probe range bands, nearest first. */
public enum RangeBand {
    NEAR("NEAR"), SHORT("SHORT"), MEDIUM("MEDIUM"), LONG("LONG"), EXTENDED("EXTENDED");

    private final String label;

    RangeBand(String label) { this.label = label; }

    public String label() { return label; }

    public static RangeBand of(int index) { return values()[index]; }
}
