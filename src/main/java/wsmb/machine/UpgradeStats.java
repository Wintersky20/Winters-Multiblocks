package wsmb.machine;

/** Combined effect of everything in the upgrade slots. */
public final class UpgradeStats {
    public static final UpgradeStats NONE = new UpgradeStats(1.0, 1.0, 1.0);

    /** Processing speed multiplier (2.0 = twice as fast). */
    public final double speed;
    /** Power use multiplier, applies to FE per tick AND to fuel burned per tick (0.5 = half). */
    public final double energy;
    /** Output multiplier for item and fluid outputs (1.5 = +50%, fractions are rolled per craft for items). */
    public final double output;

    public UpgradeStats(double speed, double energy, double output) {
        this.speed = speed;
        this.energy = energy;
        this.output = output;
    }
}
