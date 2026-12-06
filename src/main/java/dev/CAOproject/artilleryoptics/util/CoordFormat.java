package dev.CAOproject.artilleryoptics.util;

/** Coordinates are shown in blocks with an "M" prefix standing for minus: -120 reads M120. */
public final class CoordFormat {
    private CoordFormat() {}

    public static String of(double value) {
        long rounded = Math.round(value);
        return rounded < 0 ? "M" + (-rounded) : Long.toString(rounded);
    }
}
