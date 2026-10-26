package wsmb.block;

import javax.annotation.Nullable;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.BlockPos;
import net.minecraftforge.common.capabilities.Capability;
import wsmb.machine.TileEntityMachine;

public class TilePort extends TileEntity {
    private BlockPos controller;

    public void setController(BlockPos pos) {
        if (pos == null ? controller != null : !pos.equals(controller)) {
            controller = pos;
            markDirty();
        }
    }

    @Nullable
    public BlockPos getControllerPos() { return controller; }

    @Nullable
    private TileEntityMachine machine() {
        if (controller == null || world == null || !world.isBlockLoaded(controller)) return null;
        TileEntity te = world.getTileEntity(controller);
        if (te instanceof TileEntityMachine && ((TileEntityMachine) te).isFormed()) return (TileEntityMachine) te;
        return null;
    }

    @Override
    public boolean hasCapability(Capability<?> capability, @Nullable EnumFacing facing) {
        TileEntityMachine m = machine();
        return m != null ? m.hasCapability(capability, facing) : super.hasCapability(capability, facing);
    }

    @Nullable
    @Override
    public <T> T getCapability(Capability<T> capability, @Nullable EnumFacing facing) {
        TileEntityMachine m = machine();
        return m != null ? m.getCapability(capability, facing) : super.getCapability(capability, facing);
    }

    @Override
    public NBTTagCompound writeToNBT(NBTTagCompound tag) {
        super.writeToNBT(tag);
        if (controller != null) {
            tag.setInteger("cx", controller.getX());
            tag.setInteger("cy", controller.getY());
            tag.setInteger("cz", controller.getZ());
        }
        return tag;
    }

    @Override
    public void readFromNBT(NBTTagCompound tag) {
        super.readFromNBT(tag);
        controller = tag.hasKey("cx") ? new BlockPos(tag.getInteger("cx"), tag.getInteger("cy"), tag.getInteger("cz")) : null;
    }
}
