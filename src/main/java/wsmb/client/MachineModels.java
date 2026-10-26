package wsmb.client;

import com.google.common.collect.ImmutableMap;
import java.util.HashMap;
import java.util.Map;
import javax.annotation.Nullable;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.block.model.IBakedModel;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import net.minecraft.util.ResourceLocation;
import net.minecraftforge.client.event.ModelBakeEvent;
import net.minecraftforge.client.event.TextureStitchEvent;
import net.minecraftforge.client.model.IModel;
import net.minecraftforge.client.model.ModelLoaderRegistry;
import net.minecraftforge.client.model.obj.OBJLoader;
import net.minecraftforge.common.model.TRSRTransformation;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;
import wsmb.WSMB;
import wsmb.config.MachineDefinition;
import wsmb.registry.MachineRegistry;

/** Loads, stitches textures for, bakes and caches the per-machine 3D models (OBJ or vanilla JSON). */
@SideOnly(Side.CLIENT)
@Mod.EventBusSubscriber(modid = WSMB.MODID, value = Side.CLIENT)
public final class MachineModels {
    private static final Map<String, IBakedModel> BAKED = new HashMap<>();

    private MachineModels() {}

    public static ResourceLocation location(MachineDefinition d) {
        return new ResourceLocation(d.render.model.trim());
    }

    /** Must run before models are loaded (ModelRegistryEvent). */
    public static void registerDomains() {
        for (MachineDefinition d : MachineRegistry.all()) {
            if (d.render.enabled()) OBJLoader.INSTANCE.addDomain(location(d).getResourceDomain());
        }
    }

    private static IModel load(MachineDefinition d) throws Exception {
        ResourceLocation loc = location(d);
        IModel model = ModelLoaderRegistry.getModel(loc);
        if (loc.getResourcePath().endsWith(".obj")) {
            model = model.process(ImmutableMap.of("flip-v", String.valueOf(d.render.flipV)));
        }
        return model;
    }

    /** The model's textures must be in the block atlas, so register them while it is being stitched. */
    @SubscribeEvent
    public static void onTextureStitch(TextureStitchEvent.Pre event) {
        for (MachineDefinition d : MachineRegistry.all()) {
            if (!d.render.enabled()) continue;
            try {
                for (ResourceLocation tex : load(d).getTextures()) {
                    event.getMap().registerSprite(tex);
                }
                d.render.failed = false;
            } catch (Exception e) {
                d.render.failed = true;
                WSMB.LOGGER.error("[wsmb] Machine '{}': cannot load model '{}': {}", d.id, d.render.model, e.toString());
            }
        }
    }

    @SubscribeEvent
    public static void onModelBake(ModelBakeEvent event) {
        BAKED.clear();
    }

    @Nullable
    public static IBakedModel get(MachineDefinition d) {
        IBakedModel baked = BAKED.get(d.id);
        if (baked != null) return baked;
        if (d.render.failed) return null;
        try {
            baked = load(d).bake(TRSRTransformation.identity(), DefaultVertexFormats.BLOCK,
                    loc -> Minecraft.getMinecraft().getTextureMapBlocks().getAtlasSprite(loc.toString()));
            BAKED.put(d.id, baked);
            return baked;
        } catch (Exception e) {
            d.render.failed = true;
            WSMB.LOGGER.error("[wsmb] Machine '{}': cannot bake model '{}': {}", d.id, d.render.model, e.toString());
            return null;
        }
    }
}
