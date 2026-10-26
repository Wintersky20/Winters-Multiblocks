package wsmb.api;

import java.util.List;
import javax.annotation.Nullable;
import wsmb.WSMB;
import wsmb.config.DefinitionValidator;
import wsmb.config.MachineDefinition;
import wsmb.recipe.MachineRecipe;
import wsmb.registry.BehaviorRegistry;
import wsmb.registry.MachineRecipeRegistry;
import wsmb.registry.MachineRegistry;

/**
 * Public entry point for other mods. Call {@link #registerMachine} / {@link #registerBehavior}
 * during preInit (before the block registry event) so controller blocks can be created.
 */
public final class WSMBApi {
    private WSMBApi() {}

    /** Register a machine from Java. Returns false (and logs) when the definition is invalid. */
    public static boolean registerMachine(MachineDefinition def) {
        MachineRegistry.ensureLoaded();
        return MachineRegistry.register(def, "api");
    }

    public static void registerBehavior(String id, IMachineBehavior behavior) {
        BehaviorRegistry.register(id, behavior);
    }

    /** Registers a recipe, logging problems instead of throwing. */
    public static boolean registerRecipe(IMachineRecipe recipe) {
        if (recipe instanceof MachineRecipe) {
            List<String> errors = ((MachineRecipe) recipe).validate();
            if (!errors.isEmpty()) {
                WSMB.LOGGER.error("[wsmb] Invalid recipe '{}' for machine '{}': {}", recipe.getId(), recipe.getMachineId(), errors);
                return false;
            }
        }
        return MachineRecipeRegistry.register(recipe);
    }

    public static MachineRecipe.Builder recipeBuilder(String machineId) {
        return MachineRecipe.builder(machineId);
    }

    @Nullable
    public static MachineDefinition getMachine(String id) {
        return MachineRegistry.get(id);
    }
}
