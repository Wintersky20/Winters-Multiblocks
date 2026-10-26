package wsmb.config;

/** How a machine is powered. */
public enum PowerMode {
    /** needs nothing */
    NONE,
    /** Forge Energy (FE) only */
    ENERGY,
    /** solid fuel only (coal, charcoal, wood, ... anything with a burn time) */
    FUEL,
    /** FE when the buffer can pay for the tick, otherwise solid fuel */
    BOTH;

    public boolean usesEnergy() { return this == ENERGY || this == BOTH; }
    public boolean usesFuel() { return this == FUEL || this == BOTH; }

    public static PowerMode parse(String s) {
        String v = s.trim().toLowerCase();
        switch (v) {
            case "none": return NONE;
            case "energy": case "fe": case "rf": return ENERGY;
            case "fuel": case "solid": case "solid_fuel": return FUEL;
            case "both": case "hybrid": case "energy_or_fuel": return BOTH;
            default: throw new IllegalArgumentException("unknown power.mode '" + s + "' (use none, energy, fuel or both)");
        }
    }
}
