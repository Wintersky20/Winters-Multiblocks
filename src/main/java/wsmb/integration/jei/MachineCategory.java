package wsmb.integration.jei;

import java.util.List;
import mezz.jei.api.IGuiHelper;
import mezz.jei.api.gui.IDrawable;
import mezz.jei.api.gui.IDrawableAnimated;
import mezz.jei.api.gui.IGuiFluidStackGroup;
import mezz.jei.api.gui.IGuiItemStackGroup;
import mezz.jei.api.gui.IRecipeLayout;
import mezz.jei.api.ingredients.IIngredients;
import mezz.jei.api.ingredients.VanillaTypes;
import mezz.jei.api.recipe.IRecipeCategory;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Gui;
import net.minecraft.item.ItemStack;
import net.minecraft.util.ResourceLocation;
import net.minecraftforge.fluids.FluidStack;
import wsmb.WSMB;
import wsmb.config.MachineDefinition;

/**
 * One automatically generated JEI category per machine.
 * Layout (all coordinates are the top-left of an 18x18 slot frame or 18x38 tank frame):
 * [fluid in] [item in grid] -> arrow -> [item out grid] [fluid out], text row below.
 * Everything that is not an ingredient (tank frames, arrow, text) is drawn from the wrapper's drawInfo,
 * which JEI always calls, so it does not depend on category-level draw hooks.
 */
public class MachineCategory implements IRecipeCategory<MachineRecipeWrapper> {
    private static final ResourceLocation FURNACE = new ResourceLocation("minecraft", "textures/gui/container/furnace.png");
    private static final int PAD = 4;
    static final int TANK_W = 18;
    static final int TANK_H = 38;
    private static final int TEXT_H = 12;

    private final MachineDefinition def;
    private final String uid;
    private final IDrawable background;
    private final IDrawable slot;
    private final IDrawableAnimated arrow;

    private final int inCols, outCols;
    private final int fluidInX, itemInX, arrowX, itemOutX, fluidOutX;
    private final int bodyH, width, height;

    public MachineCategory(MachineDefinition def, IGuiHelper gui) {
        this.def = def;
        this.uid = WSMBJeiPlugin.uid(def);
        MachineDefinition.MachineConfig m = def.machine;
        inCols = Math.max(1, Math.min(m.itemInputs, 3));
        outCols = Math.max(1, Math.min(m.itemOutputs, 2));

        int x = PAD;
        fluidInX = x;
        x += m.fluidInputs * (TANK_W + 2);
        itemInX = x;
        x += m.itemInputs > 0 ? inCols * 18 + 6 : 0;
        arrowX = x;
        x += 24 + 6;
        itemOutX = x;
        x += m.itemOutputs > 0 ? outCols * 18 + 6 : 0;
        fluidOutX = x;
        x += m.fluidOutputs * (TANK_W + 2);

        int inRows = (m.itemInputs + inCols - 1) / inCols;
        int outRows = (m.itemOutputs + outCols - 1) / outCols;
        int tanks = (m.fluidInputs > 0 || m.fluidOutputs > 0) ? TANK_H : 0;
        bodyH = Math.max(18, Math.max(Math.max(inRows, outRows) * 18, tanks));
        width = Math.max(x + PAD - 4, 116);
        height = PAD + bodyH + TEXT_H + 4;

        background = gui.createBlankDrawable(width, height);
        slot = gui.getSlotDrawable();
        arrow = gui.createAnimatedDrawable(gui.createDrawable(FURNACE, 176, 14, 24, 17), 60, IDrawableAnimated.StartDirection.LEFT, false);
    }

    @Override public String getUid() { return uid; }
    @Override public String getTitle() { return def.jei.title != null ? def.jei.title : def.displayName; }
    @Override public String getModName() { return WSMB.NAME; }
    @Override public IDrawable getBackground() { return background; }

    int getWidth() { return width; }
    int getTextY() { return PAD + bodyH + 4; }

    private int itemY(int row, int rows) { return PAD + (bodyH - rows * 18) / 2 + row * 18; }
    private int tankY() { return PAD + (bodyH - TANK_H) / 2; }
    private int fluidInFrameX(int i) { return fluidInX + i * (TANK_W + 2); }
    private int fluidOutFrameX(int i) { return fluidOutX + i * (TANK_W + 2); }

    /** Called by the wrapper: slot frames, tank frames + progress arrow. Drawn before JEI draws the ingredients on top. */
    void drawStatics(Minecraft mc, int itemIns, int itemOuts, int fluidIns, int fluidOuts) {
        int inRows = (itemIns + inCols - 1) / inCols;
        int outRows = (itemOuts + outCols - 1) / outCols;
        for (int i = 0; i < itemIns; i++) slot.draw(mc, itemInX + (i % inCols) * 18, itemY(i / inCols, inRows));
        for (int i = 0; i < itemOuts; i++) slot.draw(mc, itemOutX + (i % outCols) * 18, itemY(i / outCols, outRows));
        for (int i = 0; i < fluidIns; i++) drawTankFrame(fluidInFrameX(i), tankY());
        for (int i = 0; i < fluidOuts; i++) drawTankFrame(fluidOutFrameX(i), tankY());
        arrow.draw(mc, arrowX, PAD + (bodyH - 17) / 2);
    }

    private static void drawTankFrame(int x, int y) {
        Gui.drawRect(x, y, x + TANK_W, y + TANK_H, 0xFF373737);
        Gui.drawRect(x + 1, y + 1, x + TANK_W, y + TANK_H, 0xFFFFFFFF);
        Gui.drawRect(x + 1, y + 1, x + TANK_W - 1, y + TANK_H - 1, 0xFF4B4B4B);
    }

    @Override
    public void setRecipe(IRecipeLayout layout, MachineRecipeWrapper wrapper, IIngredients ingredients) {
        IGuiItemStackGroup items = layout.getItemStacks();
        IGuiFluidStackGroup fluids = layout.getFluidStacks();

        List<List<ItemStack>> in = ingredients.getInputs(VanillaTypes.ITEM);
        List<List<ItemStack>> out = ingredients.getOutputs(VanillaTypes.ITEM);
        int inRows = (in.size() + inCols - 1) / inCols;
        int outRows = (out.size() + outCols - 1) / outCols;
        int idx = 0;
        for (int i = 0; i < in.size(); i++) {
            items.init(idx++, true, itemInX + (i % inCols) * 18, itemY(i / inCols, inRows));
        }
        for (int i = 0; i < out.size(); i++) {
            items.init(idx++, false, itemOutX + (i % outCols) * 18, itemY(i / outCols, outRows));
        }
        items.set(ingredients);

        List<FluidStack> fin = wrapper.recipe.getFluidInputs();
        List<FluidStack> fout = wrapper.recipe.getFluidOutputs();
        int cap = 1000;
        for (FluidStack f : fin) cap = Math.max(cap, f.amount);
        for (FluidStack f : fout) cap = Math.max(cap, f.amount);
        int fidx = 0;
        for (int i = 0; i < fin.size(); i++) {
            fluids.init(fidx++, true, fluidInFrameX(i) + 1, tankY() + 1, TANK_W - 2, TANK_H - 2, cap, false, null);
        }
        for (int i = 0; i < fout.size(); i++) {
            fluids.init(fidx++, false, fluidOutFrameX(i) + 1, tankY() + 1, TANK_W - 2, TANK_H - 2, cap, false, null);
        }
        fluids.set(ingredients);
    }
}
