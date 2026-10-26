package wsmb.gui;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.inventory.GuiContainer;
import net.minecraft.client.renderer.BufferBuilder;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.renderer.texture.TextureMap;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import net.minecraft.client.resources.I18n;
import net.minecraft.inventory.Slot;
import net.minecraft.util.ResourceLocation;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.fml.common.Loader;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;
import wsmb.WSMB;
import wsmb.config.MachineDefinition;
import wsmb.machine.MachineStatus;

/** Generic machine screen. Draws a procedural panel unless the definition supplies a texture. */
@SideOnly(Side.CLIENT)
public class MachineGui extends GuiContainer {
    private final MachineContainer container;
    private final MachineDefinition def;
    private final ResourceLocation texture;
    private boolean jeiFailed;

    public MachineGui(MachineContainer container) {
        super(container);
        this.container = container;
        this.def = container.def;
        this.xSize = def.gui.width;
        this.ySize = def.gui.height;
        this.texture = def.gui.texture != null ? new ResourceLocation(def.gui.texture) : null;
    }

    private boolean jeiAvailable() {
        return !jeiFailed && def.jei.enabled && Loader.isModLoaded("jei");
    }

    @Override
    public void drawScreen(int mouseX, int mouseY, float partialTicks) {
        drawDefaultBackground();
        super.drawScreen(mouseX, mouseY, partialTicks);
        renderHoveredToolTip(mouseX, mouseY);
        drawCustomTooltips(mouseX, mouseY);
    }

    /** Clicking the progress bar shows this machine's recipes in JEI (built in, no setting). */
    @Override
    protected void mouseClicked(int mouseX, int mouseY, int mouseButton) throws IOException {
        MachineDefinition.Rect pb = def.gui.progressBar;
        if (mouseButton == 0 && jeiAvailable() && in(mouseX, mouseY, pb.x, pb.y, pb.w, pb.h)) {
            try {
                wsmb.integration.jei.JeiBridge.showRecipes(def);
            } catch (Throwable t) {
                jeiFailed = true;
                WSMB.LOGGER.warn("[wsmb] Could not open JEI recipes: {}", t.toString());
            }
            return;
        }
        super.mouseClicked(mouseX, mouseY, mouseButton);
    }

    @Override
    protected void drawGuiContainerBackgroundLayer(float partialTicks, int mouseX, int mouseY) {
        int l = guiLeft, t = guiTop;
        GlStateManager.color(1F, 1F, 1F, 1F);
        if (texture != null) {
            mc.getTextureManager().bindTexture(texture);
            drawTexturedModalRect(l, t, 0, 0, xSize, ySize);
        } else {
            drawRect(l, t, l + xSize, t + ySize, 0xFF373737);
            drawRect(l, t, l + xSize - 1, t + ySize - 1, 0xFFFFFFFF);
            drawRect(l + 1, t + 1, l + xSize - 1, t + ySize - 1, 0xFFC6C6C6);
            for (Slot s : container.inventorySlots) drawSlotFrame(l + s.xPos - 1, t + s.yPos - 1);
        }

        MachineDefinition.Rect pb = def.gui.progressBar;
        int max = container.getMaxProgress();
        int fill = max > 0 ? Math.min(pb.w, pb.w * container.getProgress() / max) : 0;
        if (texture == null || pb.u < 0) {
            drawRect(l + pb.x, t + pb.y, l + pb.x + pb.w, t + pb.y + pb.h, 0xFF555555);
            drawRect(l + pb.x, t + pb.y, l + pb.x + fill, t + pb.y + pb.h, 0xFF55DD55);
        } else {
            mc.getTextureManager().bindTexture(texture);
            drawTexturedModalRect(l + pb.x, t + pb.y, pb.u, pb.v, fill, pb.h);
        }

        if (def.gui.energyBar != null && def.powerMode.usesEnergy()) {
            MachineDefinition.Rect e = def.gui.energyBar;
            int cap = Math.max(1, container.getEnergyCapacity());
            int h = (int) ((long) e.h * container.getEnergy() / cap);
            drawRect(l + e.x - 1, t + e.y - 1, l + e.x + e.w + 1, t + e.y + e.h + 1, 0xFF373737);
            drawRect(l + e.x, t + e.y, l + e.x + e.w, t + e.y + e.h, 0xFF1B1B1B);
            drawRect(l + e.x, t + e.y + e.h - h, l + e.x + e.w, t + e.y + e.h, 0xFFC02020);
            drawRect(l + e.x, t + e.y + e.h - h, l + e.x + e.w / 2, t + e.y + e.h, 0xFFE04040);
        }

        if (def.gui.burnBar != null && def.powerMode.usesFuel()) {
            MachineDefinition.Rect b = def.gui.burnBar;
            int total = Math.max(1, container.getBurnTotal());
            int w = Math.min(b.w, (int) ((long) b.w * container.getBurnTime() / total));
            drawRect(l + b.x, t + b.y, l + b.x + b.w, t + b.y + b.h, 0xFF1B1B1B);
            drawRect(l + b.x, t + b.y, l + b.x + w, t + b.y + b.h, 0xFFFF8A1E);
        }

        int tank = 0;
        for (MachineDefinition.Rect r : def.gui.fluidInputs) drawTank(l, t, r, tank++);
        for (MachineDefinition.Rect r : def.gui.fluidOutputs) drawTank(l, t, r, tank++);

        MachineDefinition.Slot st = def.gui.status;
        drawRect(l + st.x, t + st.y, l + st.x + 6, t + st.y + 6, 0xFF000000);
        drawRect(l + st.x + 1, t + st.y + 1, l + st.x + 5, t + st.y + 5, statusColor(container.getStatus()));
    }

    private void drawSlotFrame(int x, int y) {
        drawRect(x, y, x + 18, y + 18, 0xFF373737);
        drawRect(x + 1, y + 1, x + 18, y + 18, 0xFFFFFFFF);
        drawRect(x + 1, y + 1, x + 17, y + 17, 0xFF8B8B8B);
    }

    private void drawTank(int l, int t, MachineDefinition.Rect r, int index) {
        drawRect(l + r.x - 1, t + r.y - 1, l + r.x + r.w + 1, t + r.y + r.h + 1, 0xFF373737);
        drawRect(l + r.x, t + r.y, l + r.x + r.w, t + r.y + r.h, 0xFF1B1B1B);
        FluidStack fs = container.getTankFluid(index);
        if (fs == null) return;
        int cap = container.getTankCapacity(index);
        int fill = (int) Math.min((long) r.h, (long) r.h * fs.amount / cap);
        if (fill <= 0) fill = 1;
        TextureAtlasSprite sprite = mc.getTextureMapBlocks().getAtlasSprite(fs.getFluid().getStill(fs).toString());
        int color = fs.getFluid().getColor(fs);
        GlStateManager.color(((color >> 16) & 255) / 255F, ((color >> 8) & 255) / 255F, (color & 255) / 255F, 1F);
        mc.getTextureManager().bindTexture(TextureMap.LOCATION_BLOCKS_TEXTURE);
        for (int dy = 0; dy < fill; dy += 16) {
            int dh = Math.min(16, fill - dy);
            for (int dx = 0; dx < r.w; dx += 16) {
                int dw = Math.min(16, r.w - dx);
                drawSpriteSlice(l + r.x + dx, t + r.y + r.h - dy - dh, dw, dh, sprite);
            }
        }
        GlStateManager.color(1F, 1F, 1F, 1F);
    }

    private void drawSpriteSlice(int x, int y, int w, int h, TextureAtlasSprite s) {
        float u0 = s.getMinU();
        float u1 = s.getInterpolatedU(w);
        float v0 = s.getInterpolatedV(16 - h);
        float v1 = s.getMaxV();
        Tessellator tess = Tessellator.getInstance();
        BufferBuilder bb = tess.getBuffer();
        bb.begin(7, DefaultVertexFormats.POSITION_TEX);
        bb.pos(x, y + h, zLevel).tex(u0, v1).endVertex();
        bb.pos(x + w, y + h, zLevel).tex(u1, v1).endVertex();
        bb.pos(x + w, y, zLevel).tex(u1, v0).endVertex();
        bb.pos(x, y, zLevel).tex(u0, v0).endVertex();
        tess.draw();
    }

    private static int statusColor(MachineStatus s) {
        switch (s) {
            case RUNNING: return 0xFF55FF55;
            case IDLE: return 0xFFFFFF55;
            case NO_ENERGY:
            case NO_FUEL:
            case NO_POWER:
            case OUTPUT_FULL: return 0xFFFFAA00;
            case NO_RECIPE: return 0xFF909090;
            default: return 0xFFFF5555;
        }
    }

    @Override
    protected void drawGuiContainerForegroundLayer(int mouseX, int mouseY) {
        fontRenderer.drawString(def.displayName, 8, 6, 0x404040);
        fontRenderer.drawString(I18n.format("container.inventory"), def.gui.playerInventoryX, def.gui.playerInventoryY - 10, 0x404040);
        String status = I18n.format("wsmb.status." + container.getStatus().key);
        MachineDefinition.Slot st = def.gui.status;
        fontRenderer.drawString(status, st.x - 4 - fontRenderer.getStringWidth(status), st.y - 1, 0x404040);
    }

    private boolean in(int mx, int my, int x, int y, int w, int h) {
        return mx >= guiLeft + x && mx < guiLeft + x + w && my >= guiTop + y && my < guiTop + y + h;
    }

    private void drawCustomTooltips(int mx, int my) {
        MachineDefinition.Rect pb = def.gui.progressBar;
        if (in(mx, my, pb.x, pb.y, pb.w, pb.h)) {
            List<String> lines = new ArrayList<>();
            if (container.getMaxProgress() > 0) {
                lines.add(String.format("%d%%", 100 * container.getProgress() / container.getMaxProgress()));
            }
            if (jeiAvailable()) lines.add(I18n.format("wsmb.gui.show_recipes"));
            if (!lines.isEmpty()) drawHoveringText(lines, mx, my);
        }
        if (def.gui.energyBar != null && def.powerMode.usesEnergy()) {
            MachineDefinition.Rect e = def.gui.energyBar;
            if (in(mx, my, e.x, e.y, e.w, e.h)) {
                List<String> lines = new ArrayList<>();
                lines.add(I18n.format("wsmb.gui.energy", container.getEnergy(), container.getEnergyCapacity()));
                drawHoveringText(lines, mx, my);
            }
        }
        if (def.gui.burnBar != null && def.powerMode.usesFuel()) {
            MachineDefinition.Rect b = def.gui.burnBar;
            if (in(mx, my, b.x, b.y - 18, b.w, b.h + 18)) {
                List<String> lines = new ArrayList<>();
                lines.add(I18n.format("wsmb.gui.burn_time", String.format("%.1f", container.getBurnTime() / 20.0)));
                drawHoveringText(lines, mx, my);
            }
        }
        // labels for EMPTY fuel / upgrade slots (filled slots show the normal item tooltip)
        labelEmptySlots(mx, my, container.getFuelStart(), container.getFuelCount(), "wsmb.gui.fuel_slot");
        labelEmptySlots(mx, my, container.getUpgradeStart(), container.getUpgradeCount(), "wsmb.gui.upgrade_slot");

        int tank = 0;
        List<MachineDefinition.Rect> all = new ArrayList<>(def.gui.fluidInputs);
        all.addAll(def.gui.fluidOutputs);
        for (MachineDefinition.Rect r : all) {
            if (in(mx, my, r.x, r.y, r.w, r.h)) {
                List<String> lines = new ArrayList<>();
                FluidStack fs = container.getTankFluid(tank);
                if (fs == null) {
                    lines.add(I18n.format("wsmb.gui.fluid_empty"));
                } else {
                    lines.add(fs.getLocalizedName());
                    lines.add(fs.amount + " / " + container.getTankCapacity(tank) + " mB");
                }
                drawHoveringText(lines, mx, my);
            }
            tank++;
        }
    }

    private void labelEmptySlots(int mx, int my, int start, int count, String key) {
        for (int i = start; i < start + count; i++) {
            Slot s = container.inventorySlots.get(i);
            if (!s.getHasStack() && in(mx, my, s.xPos, s.yPos, 16, 16)) {
                List<String> lines = new ArrayList<>();
                lines.add(I18n.format(key));
                drawHoveringText(lines, mx, my);
            }
        }
    }
}
