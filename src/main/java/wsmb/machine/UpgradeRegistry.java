package wsmb.machine;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import net.minecraft.item.ItemStack;
import net.minecraftforge.items.IItemHandler;
import wsmb.WSMB;
import wsmb.config.MachineDefinition;
import wsmb.recipe.ItemInput;
import wsmb.recipe.RecipeParser;

/** Which items are upgrades for a machine and what they do. */
public final class UpgradeRegistry {
    private UpgradeRegistry() {}

    public static void resolve(MachineDefinition d) {
        d.upgradeEntries.clear();
        if (d.upgrades.items == null) return;
        int index = 0;
        for (JsonElement el : d.upgrades.items) {
            index++;
            try {
                JsonObject o = el.getAsJsonObject();
                ItemInput in = RecipeParser.parseIngredient(o);
                double speed = o.has("speed") ? o.get("speed").getAsDouble() : 1.0;
                double energy = o.has("energy") ? o.get("energy").getAsDouble() : 1.0;
                double output = o.has("output") ? o.get("output").getAsDouble() : 1.0;
                if (speed <= 0 || energy < 0 || output < 0) throw new IllegalArgumentException("speed must be > 0, energy and output >= 0");
                d.upgradeEntries.add(new UpgradeEntry(in, speed, energy, output));
            } catch (Exception e) {
                WSMB.LOGGER.error("[wsmb] Machine '{}': upgrades.items entry #{} ignored: {}", d.id, index, e.getMessage() != null ? e.getMessage() : e.toString());
            }
        }
    }

    public static UpgradeEntry find(MachineDefinition d, ItemStack stack) {
        if (stack.isEmpty()) return null;
        for (UpgradeEntry e : d.upgradeEntries) {
            if (e.input.matches(stack)) return e;
        }
        return null;
    }

    public static boolean isUpgrade(MachineDefinition d, ItemStack stack) {
        return find(d, stack) != null;
    }

    /** Effects multiply; a stack of n items applies its effect n times. */
    public static UpgradeStats compute(MachineDefinition d, IItemHandler slots) {
        double speed = 1, energy = 1, output = 1;
        for (int i = 0; i < slots.getSlots(); i++) {
            ItemStack s = slots.getStackInSlot(i);
            UpgradeEntry e = find(d, s);
            if (e == null) continue;
            speed *= Math.pow(e.speed, s.getCount());
            energy *= Math.pow(e.energy, s.getCount());
            output *= Math.pow(e.output, s.getCount());
        }
        speed = Math.max(0.05, Math.min(speed, 64));
        energy = Math.max(0.0, Math.min(energy, 64));
        output = Math.max(0.0, Math.min(output, 64));
        return new UpgradeStats(speed, energy, output);
    }
}
