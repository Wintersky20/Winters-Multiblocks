package wsmb.machine;

import wsmb.recipe.ItemInput;

/** A custom fuel from the machine JSON: which item and how many burn ticks it gives. */
public final class FuelEntry {
    public final ItemInput input;
    public final int burnTime;

    public FuelEntry(ItemInput input, int burnTime) {
        this.input = input;
        this.burnTime = burnTime;
    }
}
