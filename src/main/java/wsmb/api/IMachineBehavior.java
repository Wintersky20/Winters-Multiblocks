package wsmb.api;

import javax.annotation.Nullable;
import wsmb.registry.MachineRecipeRegistry;

/**
 * Pluggable machine logic. Reference a registered behavior from JSON with {@code "type": "modid:name"}.
 * Every method has a sensible default, override only what you need.
 */
public interface IMachineBehavior {
    /** Pick the recipe to work on. Called when no recipe is in progress. */
    @Nullable
    default IMachineRecipe findRecipe(IWSMBMachine machine) {
        return MachineRecipeRegistry.findRecipe(machine);
    }

    /** Extra gate (redstone, biome, time of day...). Progress pauses while false. */
    default boolean canProcess(IWSMBMachine machine, IMachineRecipe recipe) {
        return true;
    }

    /** Called every server tick while the structure is formed. */
    default void onTick(IWSMBMachine machine) {}

    default void onRecipeComplete(IWSMBMachine machine, IMachineRecipe recipe) {}
}
