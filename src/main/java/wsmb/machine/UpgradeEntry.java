package wsmb.machine;

import wsmb.recipe.ItemInput;

/** An item that works as an upgrade for one machine, with its multipliers (1.0 = no change). */
public final class UpgradeEntry {
    public final ItemInput input;
    public final double speed;
    public final double energy;
    public final double output;

    public UpgradeEntry(ItemInput input, double speed, double energy, double output) {
        this.input = input;
        this.speed = speed;
        this.energy = energy;
        this.output = output;
    }
}
