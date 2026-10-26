package wsmb.recipe;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.JsonToNBT;
import net.minecraft.nbt.NBTException;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.ResourceLocation;
import net.minecraftforge.fluids.Fluid;
import net.minecraftforge.fluids.FluidRegistry;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.oredict.OreDictionary;

/** Parses recipe objects of the machine JSON ("recipes" array). */
public final class RecipeParser {
    private RecipeParser() {}

    /** @throws IllegalArgumentException with a readable message. */
    public static MachineRecipe parse(String machineId, JsonObject o) {
        MachineRecipe.Builder b = MachineRecipe.builder(machineId);
        if (o.has("id")) b.id(o.get("id").getAsString());
        if (o.has("inputs")) {
            for (JsonElement e : o.getAsJsonArray("inputs")) {
                JsonObject in = e.getAsJsonObject();
                if (in.has("ore")) b.ore(in.get("ore").getAsString(), in.has("count") ? in.get("count").getAsInt() : 1);
                else b.input(item(in));
            }
        }
        if (o.has("outputs")) {
            for (JsonElement e : o.getAsJsonArray("outputs")) b.output(item(e.getAsJsonObject()));
        }
        if (o.has("fluid_inputs")) {
            for (JsonElement e : o.getAsJsonArray("fluid_inputs")) b.fluidInput(fluid(e.getAsJsonObject()));
        }
        if (o.has("fluid_outputs")) {
            for (JsonElement e : o.getAsJsonArray("fluid_outputs")) b.fluidOutput(fluid(e.getAsJsonObject()));
        }
        if (o.has("duration")) b.duration(o.get("duration").getAsInt());
        if (o.has("energy_per_tick")) b.energyPerTick(o.get("energy_per_tick").getAsInt());
        return b.build();
    }

    /** {"ore": "oreIron"} or {"item": "mod:name", "meta": 0|"*", "nbt": "{...}"}; counts are ignored by callers that do not need them. */
    public static ItemInput parseIngredient(JsonObject o) {
        if (o.has("ore")) return ItemInput.ore(o.get("ore").getAsString(), o.has("count") ? o.get("count").getAsInt() : 1);
        return ItemInput.of(item(o));
    }

    public static ItemStack item(JsonObject o) {
        if (!o.has("item")) throw new IllegalArgumentException("item entry needs an \"item\" field");
        ResourceLocation rl = new ResourceLocation(o.get("item").getAsString());
        if (!Item.REGISTRY.containsKey(rl)) throw new IllegalArgumentException("unknown item '" + rl + "'");
        Item item = Item.REGISTRY.getObject(rl);
        int count = o.has("count") ? o.get("count").getAsInt() : 1;
        if (count < 1) throw new IllegalArgumentException("count must be >= 1 for '" + rl + "'");
        int meta = 0;
        if (o.has("meta")) {
            JsonElement m = o.get("meta");
            meta = m.isJsonPrimitive() && m.getAsString().equals("*") ? OreDictionary.WILDCARD_VALUE : m.getAsInt();
        }
        ItemStack stack = new ItemStack(item, count, meta);
        if (o.has("nbt")) {
            try {
                NBTTagCompound tag = JsonToNBT.getTagFromJson(o.get("nbt").getAsString());
                stack.setTagCompound(tag);
            } catch (NBTException ex) {
                throw new IllegalArgumentException("bad nbt for '" + rl + "': " + ex.getMessage());
            }
        }
        return stack;
    }

    private static FluidStack fluid(JsonObject o) {
        if (!o.has("fluid")) throw new IllegalArgumentException("fluid entry needs a \"fluid\" field");
        String name = o.get("fluid").getAsString();
        Fluid f = FluidRegistry.getFluid(name);
        if (f == null) throw new IllegalArgumentException("unknown fluid '" + name + "'");
        int amount = o.has("amount") ? o.get("amount").getAsInt() : 1000;
        if (amount < 1) throw new IllegalArgumentException("fluid amount must be >= 1");
        return new FluidStack(f, amount);
    }
}
