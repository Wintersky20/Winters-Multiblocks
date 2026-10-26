package wsmb.block;

import javax.annotation.Nullable;
import net.minecraft.block.Block;
import net.minecraft.block.state.IBlockState;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.network.NetworkManager;
import net.minecraft.network.play.server.SPacketUpdateTileEntity;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.text.ITextComponent;
import net.minecraft.util.text.TextComponentString;
import net.minecraftforge.common.capabilities.Capability;
import wsmb.machine.TileEntityMachine;

/** Remembers which block this proxy replaced (and its tile data) so everything can be restored. */
public class TileProxy extends TileEntity {
    private BlockPos controller;
    private IBlockState original;
    private NBTTagCompound originalTile;

    public void set(BlockPos controller, IBlockState original, @Nullable NBTTagCompound tile) {
        this.controller = controller.toImmutable();
        this.original = original;
        this.originalTile = tile;
        markDirty();
    }

    @Nullable public BlockPos getControllerPos() { return controller; }
    @Nullable public IBlockState getOriginalState() { return original; }
    @Nullable public NBTTagCompound getOriginalTile() { return originalTile; }

    /** The machine's own name, for overlays that ask the tile entity. */
    @Nullable
    @Override
    public ITextComponent getDisplayName() {
        if (controller != null && world != null && world.isBlockLoaded(controller)) {
            net.minecraft.block.Block b = world.getBlockState(controller).getBlock();
            if (b instanceof BlockController) return new TextComponentString(((BlockController) b).getDefinition().displayName);
        }
        return null;
    }

    @Nullable
    public TileEntityMachine getMachine() {
        if (controller == null || world == null || !world.isBlockLoaded(controller)) return null;
        TileEntity te = world.getTileEntity(controller);
        return te instanceof TileEntityMachine ? (TileEntityMachine) te : null;
    }

    private boolean isPort() { return original != null && original.getBlock() instanceof BlockPort; }

    @Nullable
    private TileEntityMachine portTarget() {
        if (!isPort()) return null;
        TileEntityMachine m = getMachine();
        return m != null && m.isFormed() ? m : null;
    }

    @Override
    public boolean hasCapability(Capability<?> capability, @Nullable EnumFacing facing) {
        TileEntityMachine m = portTarget();
        return m != null ? m.hasCapability(capability, facing) : super.hasCapability(capability, facing);
    }

    @Nullable
    @Override
    public <T> T getCapability(Capability<T> capability, @Nullable EnumFacing facing) {
        TileEntityMachine m = portTarget();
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
        if (original != null && original.getBlock().getRegistryName() != null) {
            tag.setString("block", original.getBlock().getRegistryName().toString());
            tag.setInteger("meta", original.getBlock().getMetaFromState(original));
        }
        if (originalTile != null) tag.setTag("tile", originalTile);
        return tag;
    }

    @Override
    public void readFromNBT(NBTTagCompound tag) {
        super.readFromNBT(tag);
        controller = tag.hasKey("cx") ? new BlockPos(tag.getInteger("cx"), tag.getInteger("cy"), tag.getInteger("cz")) : null;
        original = null;
        if (tag.hasKey("block")) {
            ResourceLocation rl = new ResourceLocation(tag.getString("block"));
            if (Block.REGISTRY.containsKey(rl)) {
                Block b = Block.REGISTRY.getObject(rl);
                original = b.getStateFromMeta(tag.getInteger("meta"));
            }
        }
        originalTile = tag.hasKey("tile") ? tag.getCompoundTag("tile") : null;
    }

    @Nullable
    @Override
    public SPacketUpdateTileEntity getUpdatePacket() {
        return new SPacketUpdateTileEntity(pos, 0, getUpdateTag());
    }

    @Override
    public void onDataPacket(NetworkManager net, SPacketUpdateTileEntity pkt) {
        readFromNBT(pkt.getNbtCompound());
    }
}
