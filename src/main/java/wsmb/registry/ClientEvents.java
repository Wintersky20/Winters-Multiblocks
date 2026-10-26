package wsmb.registry;

import net.minecraft.block.state.IBlockState;
import net.minecraft.client.renderer.block.model.ModelResourceLocation;
import net.minecraft.client.renderer.block.statemap.StateMapperBase;
import net.minecraft.item.Item;
import net.minecraft.util.ResourceLocation;
import net.minecraftforge.client.event.ModelRegistryEvent;
import net.minecraftforge.client.model.ModelLoader;
import net.minecraftforge.fml.client.registry.ClientRegistry;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.relauncher.Side;
import wsmb.WSMB;
import wsmb.block.BlockController;
import wsmb.block.WSMBBlocks;
import wsmb.client.MachineModels;
import wsmb.client.TESRMachine;
import wsmb.machine.TileEntityMachine;

/** All controllers share one blockstate/model set (assets/wsmb/blockstates/controller.json). */
@Mod.EventBusSubscriber(modid = WSMB.MODID, value = Side.CLIENT)
public final class ClientEvents {
    private ClientEvents() {}

    @SubscribeEvent
    public static void registerModels(ModelRegistryEvent event) {
        StateMapperBase mapper = new StateMapperBase() {
            @Override
            protected ModelResourceLocation getModelResourceLocation(IBlockState state) {
                return new ModelResourceLocation(new ResourceLocation(WSMB.MODID, "controller"), getPropertyString(state.getProperties()));
            }
        };
        ModelResourceLocation itemModel = new ModelResourceLocation(new ResourceLocation(WSMB.MODID, "controller"), "inventory");
        for (BlockController c : ControllerRegistry.all()) {
            ModelLoader.setCustomStateMapper(c, mapper);
            ModelLoader.setCustomModelResourceLocation(Item.getItemFromBlock(c), 0, itemModel);
        }
        ModelLoader.setCustomModelResourceLocation(Item.getItemFromBlock(WSMBBlocks.CASING), 0,
                new ModelResourceLocation(WSMBBlocks.CASING.getRegistryName(), "inventory"));
        ModelLoader.setCustomModelResourceLocation(Item.getItemFromBlock(WSMBBlocks.PORT), 0,
                new ModelResourceLocation(WSMBBlocks.PORT.getRegistryName(), "inventory"));

        MachineModels.registerDomains();
        ClientRegistry.bindTileEntitySpecialRenderer(TileEntityMachine.class, new TESRMachine());
    }
}
