package wsmb.integration.groovyscript;

import com.cleanroommc.groovyscript.api.GroovyLog;
import com.cleanroommc.groovyscript.api.IIngredient;
import com.cleanroommc.groovyscript.registry.VirtualizedRegistry;
import java.util.ArrayList;
import java.util.Collections;
import net.minecraft.item.ItemStack;
import wsmb.api.IMachineRecipe;
import wsmb.recipe.MachineRecipe;
import wsmb.registry.MachineRecipeRegistry;

/** mods.wsmb.&lt;machine&gt;: recipeBuilder(), modify(id), remove(id), removeByInput/Output, removeAll(). */
public class MachineGsRegistry extends VirtualizedRegistry<IMachineRecipe> {
    private final String machineId;

    public MachineGsRegistry(String machineId) {
        super(Collections.singletonList(machineId));
        this.machineId = machineId;
    }

    @Override
    public void onReload() {
        MachineRecipeRegistry.restoreScripted(machineId);
    }

    public GsRecipeBuilder recipeBuilder() {
        return new GsRecipeBuilder(machineId);
    }

    /** Start a replacement of an existing recipe: copies it into a builder; register() swaps it. */
    public GsRecipeBuilder modify(String id) {
        IMachineRecipe r = MachineRecipeRegistry.get(machineId, id);
        if (r == null) {
            GroovyLog.get().error("WSMB '" + machineId + "': cannot modify unknown recipe '" + id + "'");
            return new GsRecipeBuilder(machineId);
        }
        return GsRecipeBuilder.from(machineId, r);
    }

    public boolean remove(String id) {
        boolean ok = MachineRecipeRegistry.removeScripted(machineId, id);
        if (!ok) GroovyLog.get().error("WSMB '" + machineId + "': no recipe with id '" + id + "' to remove");
        return ok;
    }

    public void removeByOutput(IIngredient out) {
        int n = 0;
        for (IMachineRecipe r : new ArrayList<>(MachineRecipeRegistry.getRecipes(machineId))) {
            boolean hit = false;
            for (ItemStack s : r.getDisplayItemOutputs()) if (out.test(s)) hit = true;
            if (hit && MachineRecipeRegistry.removeScripted(machineId, r.getId())) n++;
        }
        if (n == 0) GroovyLog.get().warn("WSMB '" + machineId + "': removeByOutput matched no recipes");
    }

    public void removeByInput(IIngredient in) {
        int n = 0;
        for (IMachineRecipe r : new ArrayList<>(MachineRecipeRegistry.getRecipes(machineId))) {
            boolean hit = false;
            for (java.util.List<ItemStack> alts : r.getDisplayItemInputs()) {
                for (ItemStack s : alts) if (in.test(s)) hit = true;
            }
            if (hit && MachineRecipeRegistry.removeScripted(machineId, r.getId())) n++;
        }
        if (n == 0) GroovyLog.get().warn("WSMB '" + machineId + "': removeByInput matched no recipes");
    }

    public void removeAll() {
        for (IMachineRecipe r : new ArrayList<>(MachineRecipeRegistry.getRecipes(machineId))) {
            MachineRecipeRegistry.removeScripted(machineId, r.getId());
        }
    }

    public Iterable<IMachineRecipe> streamRecipes() {
        return MachineRecipeRegistry.getRecipes(machineId);
    }
}
