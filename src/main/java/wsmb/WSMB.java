package wsmb;

import net.minecraft.creativetab.CreativeTabs;
import net.minecraft.item.ItemStack;
import net.minecraft.util.ResourceLocation;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.event.FMLPostInitializationEvent;
import net.minecraftforge.fml.common.event.FMLPreInitializationEvent;
import net.minecraftforge.fml.common.network.NetworkRegistry;
import net.minecraftforge.fml.common.registry.GameRegistry;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import wsmb.block.BlockController;
import wsmb.block.WSMBBlocks;
import wsmb.block.TilePort;
import wsmb.block.TileProxy;
import wsmb.gui.GuiHandler;
import wsmb.machine.TileEntityMachine;
import wsmb.recipe.RecipeLoader;
import wsmb.registry.ControllerRegistry;
import wsmb.registry.MachineRegistry;

/**
 * Winters' Multiblocks (WSMB): standalone, JSON driven multiblock machine framework.
 * No dependency on Techguns. JEI and GroovyScript are optional.
 */
@Mod(modid = WSMB.MODID, name = WSMB.NAME, version = WSMB.VERSION, acceptedMinecraftVersions = "[1.12.2]",
        dependencies = "required-after:forge@[14.23.5.2847,);after:jei;after:groovyscript")
public class WSMB {
    public static final String MODID = "wsmb";
    public static final String NAME = "Winters' Multiblocks";
    public static final String VERSION = "1.0.0";
    public static final Logger LOGGER = LogManager.getLogger(MODID);

    @Mod.Instance(MODID)
    public static WSMB instance;

    public static final CreativeTabs TAB = new CreativeTabs("wsmb") {
        @Override
        public ItemStack getTabIconItem() {
            for (BlockController c : ControllerRegistry.all()) {
                return new ItemStack(c);
            }
            return new ItemStack(WSMBBlocks.CASING);
        }
    };

    @Mod.EventHandler
    public void preInit(FMLPreInitializationEvent event) {
        MachineRegistry.ensureLoaded();
        GameRegistry.registerTileEntity(TileEntityMachine.class, new ResourceLocation(MODID, "machine"));
        GameRegistry.registerTileEntity(TilePort.class, new ResourceLocation(MODID, "port"));
        GameRegistry.registerTileEntity(TileProxy.class, new ResourceLocation(MODID, "proxy"));
        NetworkRegistry.INSTANCE.registerGuiHandler(this, new GuiHandler());
    }

    @Mod.EventHandler
    public void postInit(FMLPostInitializationEvent event) {
        MachineRegistry.resolveAll();
        RecipeLoader.loadJsonRecipes();
    }
}
