package wsmb.integration.jei;

import javax.annotation.Nullable;
import mezz.jei.api.ingredients.IIngredients;
import mezz.jei.api.ingredients.VanillaTypes;
import mezz.jei.api.recipe.IRecipeWrapper;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.I18n;
import wsmb.api.IMachineRecipe;
import wsmb.config.MachineDefinition;

public class MachineRecipeWrapper implements IRecipeWrapper {
    public final IMachineRecipe recipe;
    private final MachineDefinition def;
    @Nullable
    private final MachineCategory category;

    public MachineRecipeWrapper(MachineDefinition def, IMachineRecipe recipe, @Nullable MachineCategory category) {
        this.def = def;
        this.recipe = recipe;
        this.category = category;
    }

    @Override
    public void getIngredients(IIngredients ingredients) {
        ingredients.setInputLists(VanillaTypes.ITEM, recipe.getDisplayItemInputs());
        ingredients.setOutputs(VanillaTypes.ITEM, recipe.getDisplayItemOutputs());
        if (!recipe.getFluidInputs().isEmpty()) ingredients.setInputs(VanillaTypes.FLUID, recipe.getFluidInputs());
        if (!recipe.getFluidOutputs().isEmpty()) ingredients.setOutputs(VanillaTypes.FLUID, recipe.getFluidOutputs());
    }

    @Override
    public void drawInfo(Minecraft mc, int recipeWidth, int recipeHeight, int mouseX, int mouseY) {
        if (category != null) {
            category.drawStatics(mc, recipe.getDisplayItemInputs().size(), recipe.getDisplayItemOutputs().size(),
                    recipe.getFluidInputs().size(), recipe.getFluidOutputs().size());
        }
        int y = category != null ? category.getTextY() : recipeHeight - 12;
        String time = I18n.format("wsmb.jei.duration", String.format("%.1f", recipe.getDuration() / 20.0));
        mc.fontRenderer.drawString(time, 4, y, 0x404040);
        int ept = recipe.getEnergyPerTick() >= 0 ? recipe.getEnergyPerTick() : def.machine.energyPerTick;
        String right = null;
        if (def.powerMode.usesEnergy() && ept > 0) right = I18n.format("wsmb.jei.energy", ept);
        else if (def.powerMode.usesFuel()) right = I18n.format("wsmb.jei.fuel");
        if (right != null) {
            mc.fontRenderer.drawString(right, recipeWidth - 4 - mc.fontRenderer.getStringWidth(right), y, 0x404040);
        }
    }
}
