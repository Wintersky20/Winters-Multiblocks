package wsmb.integration.groovyscript;

import com.cleanroommc.groovyscript.api.GroovyLog;
import com.cleanroommc.groovyscript.api.IIngredient;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;
import java.util.function.Supplier;
import net.minecraft.item.ItemStack;
import net.minecraftforge.fluids.FluidStack;
import wsmb.api.IMachineRecipe;
import wsmb.recipe.ItemInput;
import wsmb.recipe.MachineRecipe;
import wsmb.registry.MachineRecipeRegistry;

/** Script facing builder: input(item/ore), output(item), fluidInput, fluidOutput, duration, energy, register(). */
public class GsRecipeBuilder {
    private final String machineId;
    private final MachineRecipe.Builder builder;
    private String id;
    private String replaces;
    private boolean failed;

    GsRecipeBuilder(String machineId) {
        this.machineId = machineId;
        this.builder = MachineRecipe.builder(machineId);
    }

    static GsRecipeBuilder from(String machineId, IMachineRecipe old) {
        GsRecipeBuilder b = new GsRecipeBuilder(machineId);
        b.replaces = old.getId();
        b.id = old.getId();
        b.builder.id(old.getId());
        if (old instanceof MachineRecipe) {
            MachineRecipe mr = (MachineRecipe) old;
            for (ItemInput in : mr.getInputs()) b.builder.input(in);
            for (ItemStack s : mr.getOutputs()) b.builder.output(s);
        }
        for (FluidStack f : old.getFluidInputs()) b.builder.fluidInput(f);
        for (FluidStack f : old.getFluidOutputs()) b.builder.fluidOutput(f);
        b.builder.duration(old.getDuration());
        b.builder.energyPerTick(old.getEnergyPerTick());
        return b;
    }

    public GsRecipeBuilder id(String id) { this.id = id; builder.id(id); return this; }

    public GsRecipeBuilder input(IIngredient ingredient) {
        if (ingredient == null) { fail("input is null (unknown item?)"); return this; }
        final IIngredient ing = ingredient;
        ItemStack[] matching = ing.getMatchingStacks();
        final List<ItemStack> display = new ArrayList<>();
        for (ItemStack s : matching) display.add(s.copy());
        builder.input(ItemInput.custom(new Predicate<ItemStack>() {
            @Override public boolean test(ItemStack s) { return ing.test(s); }
        }, new Supplier<List<ItemStack>>() {
            @Override public List<ItemStack> get() { return display; }
        }, Math.max(1, ing.getAmount())));
        return this;
    }

    public GsRecipeBuilder input(IIngredient... ingredients) {
        for (IIngredient i : ingredients) input(i);
        return this;
    }

    public GsRecipeBuilder output(ItemStack stack) {
        if (stack == null || stack.isEmpty()) { fail("output is empty (unknown item?)"); return this; }
        builder.output(stack);
        return this;
    }

    public GsRecipeBuilder output(ItemStack... stacks) {
        for (ItemStack s : stacks) output(s);
        return this;
    }

    public GsRecipeBuilder fluidInput(FluidStack fluid) {
        if (fluid == null) { fail("fluid input is null (unknown fluid?)"); return this; }
        builder.fluidInput(fluid);
        return this;
    }

    public GsRecipeBuilder fluidOutput(FluidStack fluid) {
        if (fluid == null) { fail("fluid output is null (unknown fluid?)"); return this; }
        builder.fluidOutput(fluid);
        return this;
    }

    public GsRecipeBuilder duration(int ticks) { builder.duration(ticks); return this; }

    /** FE per tick. */
    public GsRecipeBuilder energy(int perTick) { builder.energyPerTick(perTick); return this; }
    public GsRecipeBuilder energyPerTick(int perTick) { return energy(perTick); }

    public GsRecipeBuilder clearInputs() { builder.clearInputs(); return this; }
    public GsRecipeBuilder clearOutputs() { builder.clearOutputs(); return this; }

    private void fail(String msg) {
        failed = true;
        GroovyLog.get().error("WSMB '" + machineId + "' recipe: " + msg);
    }

    public IMachineRecipe register() {
        if (failed) return null;
        MachineRecipe r = builder.build();
        List<String> errors = r.validate();
        if (!errors.isEmpty()) {
            for (String e : errors) GroovyLog.get().error("WSMB '" + machineId + "' recipe '" + r.getId() + "': " + e);
            return null;
        }
        if (replaces != null) MachineRecipeRegistry.removeScripted(machineId, replaces);
        return MachineRecipeRegistry.addScripted(r) ? r : null;
    }

    /** Alias so both .register() and .buildAndRegister() work in scripts. */
    public IMachineRecipe buildAndRegister() { return register(); }
}
