package wsmb.gui;

import javax.annotation.Nullable;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraftforge.fml.common.network.IGuiHandler;
import wsmb.machine.TileEntityMachine;

public class GuiHandler implements IGuiHandler {
    @Nullable
    @Override
    public Object getServerGuiElement(int id, EntityPlayer player, World world, int x, int y, int z) {
        TileEntity te = world.getTileEntity(new BlockPos(x, y, z));
        return te instanceof TileEntityMachine && ((TileEntityMachine) te).getDefinition() != null
                ? new MachineContainer(player.inventory, (TileEntityMachine) te) : null;
    }

    @Nullable
    @Override
    public Object getClientGuiElement(int id, EntityPlayer player, World world, int x, int y, int z) {
        TileEntity te = world.getTileEntity(new BlockPos(x, y, z));
        return te instanceof TileEntityMachine && ((TileEntityMachine) te).getDefinition() != null
                ? new MachineGui(new MachineContainer(player.inventory, (TileEntityMachine) te)) : null;
    }
}
