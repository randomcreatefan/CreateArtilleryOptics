// Artillery Optics: hobby Minecraft 1.20.1 (Fabric) mod, addon for Create Big Cannons.
// Cannons, targets, probes and firing solutions here are in-game blocks, entities and coordinates only.
package dev.CAOproject.artilleryoptics.recon;

/**
 * What the reconnaissance core knows about one block position. UNKNOWN (for example an unloaded chunk) is never the
 * same thing as OPEN (known empty space). Property values the source could not provide are NaN, not zero.
 *
 * @param hardness          vanilla hardness (destroy time); negative (-1) means unbreakable
 * @param blastResistance   vanilla blast resistance
 * @param cbcToughness      Create Big Cannons armor toughness (momentum threshold for breaking through), NaN if unavailable
 * @param cbcHardness       Create Big Cannons armor hardness (bounce and shatter), NaN if unavailable
 */
public record BlockCell(Kind kind, String blockId, double hardness, double blastResistance,
                        double cbcToughness, double cbcHardness) {
    public enum Kind { UNKNOWN, OPEN, SOLID }

    public static final BlockCell UNKNOWN = new BlockCell(Kind.UNKNOWN, "", Double.NaN, Double.NaN, Double.NaN, Double.NaN);
    public static final BlockCell OPEN = new BlockCell(Kind.OPEN, "", Double.NaN, Double.NaN, Double.NaN, Double.NaN);

    public static BlockCell solid(String blockId, double hardness, double blastResistance) {
        return new BlockCell(Kind.SOLID, blockId, hardness, blastResistance, Double.NaN, Double.NaN);
    }

    public static BlockCell solid(String blockId, double hardness, double blastResistance,
                                  double cbcToughness, double cbcHardness) {
        return new BlockCell(Kind.SOLID, blockId, hardness, blastResistance, cbcToughness, cbcHardness);
    }
}
