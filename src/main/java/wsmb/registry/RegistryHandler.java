package wsmb.registry;

import net.minecraft.block.Block;
import net.minecraft.init.Blocks;
import net.minecraft.item.Item;
import net.minecraft.item.ItemBlock;
import net.minecraft.item.ItemStack;
import net.minecraft.item.crafting.IRecipe;
import net.minecraft.util.ResourceLocation;
import net.minecraftforge.event.RegistryEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.oredict.ShapedOreRecipe;
import wsmb.WSMB;
import wsmb.block.BlockController;
import wsmb.block.ItemBlockController;
import wsmb.block.WSMBBlocks;
import wsmb.config.MachineDefinition;
import wsmb.config.WSMBConfig;

@Mod.EventBusSubscriber(modid = WSMB.MODID)
public final class RegistryHandler {
    private RegistryHandler() {}

    @SubscribeEvent
    public static void registerBlocks(RegistryEvent.Register<Block> event) {
        MachineRegistry.ensureLoaded();
        event.getRegistry().registerAll(WSMBBlocks.CASING, WSMBBlocks.PORT, WSMBBlocks.PROXY);
        for (MachineDefinition d : MachineRegistry.all()) {
            if (ControllerRegistry.get(d.id) != null) continue;
            BlockController b = new BlockController(d);
            ControllerRegistry.put(d.id, b);
            event.getRegistry().register(b);
        }
    }

    @SubscribeEvent
    public static void registerItems(RegistryEvent.Register<Item> event) {
        event.getRegistry().register(new ItemBlock(WSMBBlocks.CASING).setRegistryName(WSMBBlocks.CASING.getRegistryName()));
        event.getRegistry().register(new ItemBlock(WSMBBlocks.PORT).setRegistryName(WSMBBlocks.PORT.getRegistryName()));
        for (BlockController c : ControllerRegistry.all()) {
            event.getRegistry().register(new ItemBlockController(c).setRegistryName(c.getRegistryName()));
        }
    }

    @SubscribeEvent
    public static void registerRecipes(RegistryEvent.Register<IRecipe> event) {
        if (!WSMBConfig.registerCraftingRecipes) return;
        for (BlockController c : ControllerRegistry.all()) {
            ShapedOreRecipe r = new ShapedOreRecipe(new ResourceLocation(WSMB.MODID, "controllers"), new ItemStack(c),
                    "ICI", "CRC", "ICI",
                    'I', "ingotIron", 'C', new ItemStack(WSMBBlocks.CASING), 'R', new ItemStack(Blocks.REDSTONE_BLOCK));
            r.setRegistryName(new ResourceLocation(WSMB.MODID, c.getRegistryName().getResourcePath() + "_recipe"));
            event.getRegistry().register(r);
        }
    }
}
