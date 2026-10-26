package wsmb.recipe;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.util.List;
import wsmb.WSMB;
import wsmb.api.WSMBApi;
import wsmb.config.MachineDefinition;
import wsmb.registry.MachineRegistry;

/** Registers the recipes embedded in the machine JSON files. */
public final class RecipeLoader {
    private RecipeLoader() {}

    public static void loadJsonRecipes() {
        int ok = 0;
        int bad = 0;
        for (MachineDefinition d : MachineRegistry.all()) {
            if (d.recipes == null) continue;
            int index = 0;
            for (JsonElement el : d.recipes) {
                index++;
                String label = d.id + " recipe #" + index;
                try {
                    MachineRecipe r = RecipeParser.parse(d.id, el.getAsJsonObject());
                    List<String> errors = r.validate();
                    if (!errors.isEmpty()) {
                        WSMB.LOGGER.error("[wsmb] {} ('{}') is invalid: {}", label, r.getId(), errors);
                        bad++;
                    } else if (WSMBApi.registerRecipe(r)) {
                        ok++;
                    } else {
                        bad++;
                    }
                } catch (Exception e) {
                    WSMB.LOGGER.error("[wsmb] {} could not be read: {}", label, e.getMessage() != null ? e.getMessage() : e.toString());
                    bad++;
                }
            }
        }
        WSMB.LOGGER.info("[wsmb] Loaded {} JSON recipe(s), {} rejected.", ok, bad);
    }
}
