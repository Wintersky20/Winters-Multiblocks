package wsmb.machine;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import net.minecraft.item.ItemStack;
import net.minecraft.tileentity.TileEntityFurnace;
import wsmb.WSMB;
import wsmb.config.MachineDefinition;
import wsmb.recipe.ItemInput;
import wsmb.recipe.RecipeParser;

/** Burn times for solid-fuel machines. Custom JSON fuels win over vanilla/Forge burn times. */
public final class FuelRegistry {
    private FuelRegistry() {}

    /** postInit (items exist now). */
    public static void resolve(MachineDefinition d) {
        d.fuelEntries.clear();
        if (d.power.fuels == null) return;
        int index = 0;
        for (JsonElement el : d.power.fuels) {
            index++;
            try {
                JsonObject o = el.getAsJsonObject();
                ItemInput in = RecipeParser.parseIngredient(o);
                if (!o.has("burn_time")) throw new IllegalArgumentException("missing \"burn_time\"");
                int bt = o.get("burn_time").getAsInt();
                if (bt <= 0) throw new IllegalArgumentException("burn_time must be > 0");
                d.fuelEntries.add(new FuelEntry(in, bt));
            } catch (Exception e) {
                WSMB.LOGGER.error("[wsmb] Machine '{}': power.fuels entry #{} ignored: {}", d.id, index, e.getMessage() != null ? e.getMessage() : e.toString());
            }
        }
    }

    /** Burn ticks this stack gives in the machine (after power.fuel_burn_multiplier), 0 = not a fuel. */
    public static int burnTime(MachineDefinition d, ItemStack stack) {
        if (stack.isEmpty() || !d.powerMode.usesFuel()) return 0;
        for (FuelEntry e : d.fuelEntries) {
            if (e.input.matches(stack)) return scale(d, e.burnTime);
        }
        if (d.power.useVanillaFuels) {
            int t = TileEntityFurnace.getItemBurnTime(stack);
            if (t > 0) return scale(d, t);
        }
        return 0;
    }

    public static boolean isFuel(MachineDefinition d, ItemStack stack) {
        return burnTime(d, stack) > 0;
    }

    private static int scale(MachineDefinition d, int ticks) {
        return Math.max(1, Math.round(ticks * d.power.fuelBurnMultiplier));
    }
}
