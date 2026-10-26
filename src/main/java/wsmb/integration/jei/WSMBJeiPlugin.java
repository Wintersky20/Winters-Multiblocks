package wsmb.integration.jei;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import mezz.jei.api.IJeiRuntime;
import mezz.jei.api.IModPlugin;
import mezz.jei.api.IModRegistry;
import mezz.jei.api.JEIPlugin;
import mezz.jei.api.recipe.IRecipeCategoryRegistration;
import net.minecraft.client.Minecraft;
import net.minecraft.item.ItemStack;
import wsmb.WSMB;
import wsmb.api.IMachineRecipe;
import wsmb.block.BlockController;
import wsmb.config.MachineDefinition;
import wsmb.gui.MachineContainer;
import wsmb.registry.ControllerRegistry;
import wsmb.registry.MachineRecipeRegistry;
import wsmb.registry.MachineRegistry;

/** Creates one JEI category per enabled machine; no per-machine code needed. */
@JEIPlugin
public class WSMBJeiPlugin implements IModPlugin {
    private static IJeiRuntime runtime;
    private static final Map<String, List<MachineRecipeWrapper>> CURRENT = new HashMap<>();
    private static final Map<String, MachineCategory> CATEGORIES = new HashMap<>();
    private static boolean listening;

    public static String uid(MachineDefinition def) {
        return WSMB.MODID + ":" + def.id;
    }

    @Override
    public void registerCategories(IRecipeCategoryRegistration registry) {
        CATEGORIES.clear();
        for (MachineDefinition d : MachineRegistry.all()) {
            if (!d.jei.enabled) continue;
            MachineCategory c = new MachineCategory(d, registry.getJeiHelpers().getGuiHelper());
            CATEGORIES.put(c.getUid(), c);
            registry.addRecipeCategories(c);
        }
    }

    @Override
    public void register(IModRegistry registry) {
        CURRENT.clear();
        for (MachineDefinition d : MachineRegistry.all()) {
            if (!d.jei.enabled) continue;
            String uid = uid(d);
            List<MachineRecipeWrapper> wrappers = wrap(d);
            CURRENT.put(uid, wrappers);
            registry.addRecipes(wrappers, uid);
            BlockController c = ControllerRegistry.get(d.id);
            if (c != null) registry.addRecipeCatalyst(new ItemStack(c), uid);
            registry.getRecipeTransferRegistry().addRecipeTransferHandler(MachineContainer.class, uid,
                    0, d.machine.itemInputs, playerSlotStart(d), 36);
        }
        if (!listening) {
            listening = true;
            MachineRecipeRegistry.addListener(WSMBJeiPlugin::refresh);
        }
    }

    /** Opens JEI's recipe screen on this machine's category (used by the progress bar click). */
    public static void showCategory(String uid) {
        if (runtime != null) runtime.getRecipesGui().showCategories(Collections.singletonList(uid));
    }

    @Override
    public void onRuntimeAvailable(IJeiRuntime jeiRuntime) {
        runtime = jeiRuntime;
    }

    private static int playerSlotStart(MachineDefinition d) {
        return d.machine.itemInputs + d.machine.itemOutputs + (d.powerMode.usesFuel() ? d.power.fuelSlots : 0) + d.upgrades.slots;
    }

    private static List<MachineRecipeWrapper> wrap(MachineDefinition d) {
        List<MachineRecipeWrapper> list = new ArrayList<>();
        for (IMachineRecipe r : MachineRecipeRegistry.getRecipes(d.id)) list.add(new MachineRecipeWrapper(d, r, CATEGORIES.get(uid(d))));
        return list;
    }

    /** Called whenever recipes change (script load / reload). Rebuilds the JEI entries on the client thread. */
    public static void refresh() {
        if (runtime == null) return;
        Minecraft.getMinecraft().addScheduledTask(new Runnable() {
            @Override
            public void run() {
                try {
                    for (MachineDefinition d : MachineRegistry.all()) {
                        if (!d.jei.enabled) continue;
                        String uid = uid(d);
                        List<MachineRecipeWrapper> old = CURRENT.get(uid);
                        if (old != null) for (MachineRecipeWrapper w : old) runtime.getRecipeRegistry().removeRecipe(w, uid);
                        List<MachineRecipeWrapper> fresh = wrap(d);
                        for (MachineRecipeWrapper w : fresh) runtime.getRecipeRegistry().addRecipe(w, uid);
                        CURRENT.put(uid, fresh);
                    }
                } catch (Throwable t) {
                    WSMB.LOGGER.warn("[wsmb] JEI refresh failed: {}", t.toString());
                }
            }
        });
    }
}
