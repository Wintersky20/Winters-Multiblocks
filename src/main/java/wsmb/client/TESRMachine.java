package wsmb.client;

import net.minecraft.block.state.IBlockState;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.BufferBuilder;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.RenderHelper;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.block.model.IBakedModel;
import net.minecraft.client.renderer.texture.TextureMap;
import net.minecraft.client.renderer.tileentity.TileEntitySpecialRenderer;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;
import org.lwjgl.opengl.GL11;
import wsmb.config.MachineDefinition;
import wsmb.machine.TileEntityMachine;

/** Draws the machine's 3D model over the whole structure while it is formed. */
@SideOnly(Side.CLIENT)
public class TESRMachine extends TileEntitySpecialRenderer<TileEntityMachine> {
    @Override
    public void render(TileEntityMachine te, double x, double y, double z, float partialTicks, int destroyStage, float alpha) {
        MachineDefinition def = te.getDefinition();
        if (def == null || !def.render.enabled() || def.render.failed || !te.isFormed()) return;
        IBakedModel model = MachineModels.get(def);
        if (model == null) return;

        World world = te.getWorld();
        BlockPos pos = te.getPos();
        IBlockState state = world.getBlockState(pos);
        float angle = angleFor(te.getStructureFacing());
        float[] o = def.render.offset;
        float s = def.render.scale;

        bindTexture(TextureMap.LOCATION_BLOCKS_TEXTURE);
        RenderHelper.disableStandardItemLighting();
        GlStateManager.pushMatrix();
        GlStateManager.translate(x, y, z);
        GlStateManager.translate(0.5, 0.0, 0.5);          // pivot = centre of the controller block
        GlStateManager.rotate(angle, 0F, 1F, 0F);
        GlStateManager.scale(s, s, s);
        GlStateManager.translate(-0.5 + o[0], o[1], -0.5 + o[2]);
        GlStateManager.enableBlend();
        GlStateManager.blendFunc(GlStateManager.SourceFactor.SRC_ALPHA, GlStateManager.DestFactor.ONE_MINUS_SRC_ALPHA);
        GlStateManager.disableCull();
        GlStateManager.shadeModel(Minecraft.isAmbientOcclusionEnabled() ? GL11.GL_SMOOTH : GL11.GL_FLAT);

        Tessellator tess = Tessellator.getInstance();
        BufferBuilder buf = tess.getBuffer();
        buf.begin(GL11.GL_QUADS, DefaultVertexFormats.BLOCK);
        buf.setTranslation(-pos.getX(), -pos.getY(), -pos.getZ());
        Minecraft.getMinecraft().getBlockRendererDispatcher().getBlockModelRenderer().renderModel(world, model, state, pos, buf, false);
        buf.setTranslation(0, 0, 0);
        tess.draw();

        GlStateManager.enableCull();
        GlStateManager.disableBlend();
        GlStateManager.popMatrix();
        RenderHelper.enableStandardItemLighting();
    }

    /** Models are authored with the front toward SOUTH (+Z). */
    private static float angleFor(EnumFacing facing) {
        switch (facing) {
            case EAST: return 90F;
            case NORTH: return 180F;
            case WEST: return 270F;
            default: return 0F;
        }
    }

    @Override
    public boolean isGlobalRenderer(TileEntityMachine te) {
        return false;
    }
}
