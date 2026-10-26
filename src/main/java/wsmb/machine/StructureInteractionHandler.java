package wsmb.machine;

import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.EnumActionResult;
import net.minecraft.util.EnumHand;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import wsmb.WSMB;
import wsmb.block.BlockController;
import wsmb.config.WSMBConfig;
import wsmb.multiblock.StructureIndex;

/** Right-clicking ANY block of a formed structure opens the machine. Runs on both sides so the client does not mis-predict. */
@Mod.EventBusSubscriber(modid = WSMB.MODID)
public final class StructureInteractionHandler {
    private StructureInteractionHandler() {}

    @SubscribeEvent
    public static void onRightClickBlock(PlayerInteractEvent.RightClickBlock event) {
        if (!WSMBConfig.openGuiFromStructure) return;
        EntityPlayer player = event.getEntityPlayer();
        if (player.isSneaking() && !player.getHeldItemMainhand().isEmpty()) return; // sneak + item = place/use normally
        World world = event.getWorld();
        BlockPos clicked = event.getPos();
        if (world.getBlockState(clicked).getBlock() instanceof BlockController) return; // the controller handles itself
        BlockPos controller = StructureIndex.find(world, clicked);
        if (controller == null) return;
        TileEntity te = world.getTileEntity(controller);
        if (!(te instanceof TileEntityMachine) || !((TileEntityMachine) te).isFormed()) return;

        event.setCanceled(true);
        event.setCancellationResult(EnumActionResult.SUCCESS);
        if (!world.isRemote && event.getHand() == EnumHand.MAIN_HAND) {
            player.openGui(WSMB.instance, 0, world, controller.getX(), controller.getY(), controller.getZ());
        }
    }
}
