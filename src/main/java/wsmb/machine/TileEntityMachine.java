package wsmb.machine;

import java.util.ArrayList;
import java.util.List;
import javax.annotation.Nonnull;
import javax.annotation.Nullable;
import net.minecraft.block.Block;
import net.minecraft.block.state.IBlockState;
import net.minecraft.inventory.InventoryHelper;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.network.NetworkManager;
import net.minecraft.network.play.server.SPacketUpdateTileEntity;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.ITickable;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraftforge.common.capabilities.Capability;
import net.minecraftforge.energy.CapabilityEnergy;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.fluids.FluidTank;
import net.minecraftforge.fluids.capability.CapabilityFluidHandler;
import net.minecraftforge.fluids.capability.FluidTankProperties;
import net.minecraftforge.fluids.capability.IFluidHandler;
import net.minecraftforge.fluids.capability.IFluidTankProperties;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;
import net.minecraftforge.items.CapabilityItemHandler;
import net.minecraftforge.items.IItemHandler;
import net.minecraftforge.items.ItemStackHandler;
import wsmb.api.IMachineBehavior;
import wsmb.api.IWSMBMachine;
import wsmb.block.BlockController;
import wsmb.block.BlockPort;
import wsmb.block.BlockProxy;
import wsmb.block.TilePort;
import wsmb.block.TileProxy;
import wsmb.block.WSMBBlocks;
import wsmb.config.MachineDefinition;
import wsmb.config.WSMBConfig;
import wsmb.multiblock.StructureIndex;
import wsmb.multiblock.StructureValidator;
import wsmb.registry.BehaviorRegistry;
import wsmb.registry.MachineRegistry;

/** The one generic tile entity used by every JSON machine. Lives in the controller block. */
public class TileEntityMachine extends TileEntity implements ITickable, IWSMBMachine {
    private MachineDefinition def;
    private IMachineBehavior behavior;
    private ItemStackHandler inputs = new ItemStackHandler(0);
    private ItemStackHandler outputs = new ItemStackHandler(0);
    private ItemStackHandler fuel = new ItemStackHandler(0);
    private ItemStackHandler upgradeInv = new ItemStackHandler(0);
    private final List<FluidTank> inTanks = new ArrayList<>();
    private final List<FluidTank> outTanks = new ArrayList<>();
    private MachineEnergy energy = new MachineEnergy(0, 0, () -> {});
    private IItemHandler itemView;
    private IFluidHandler fluidView;

    private boolean formed;
    private EnumFacing structureFacing = EnumFacing.NORTH;
    private int progress;
    private int maxProgress;
    private double progressAcc;
    private int burnTime;
    private int burnTotal;
    private double fuelAcc;
    private String currentRecipe = "";
    private MachineStatus status = MachineStatus.UNFORMED;
    private int tickCount;
    private boolean disassembling;
    private UpgradeStats stats = UpgradeStats.NONE;
    private boolean statsDirty = true;

    public TileEntityMachine() {}

    /** Called by the block (new placement) or by readFromNBT (world load). */
    public void init(MachineDefinition d) {
        this.def = d;
        this.behavior = BehaviorRegistry.get(d.type);
        this.inputs = new Handler(d.machine.itemInputs);
        this.outputs = new Handler(d.machine.itemOutputs);
        this.fuel = new FuelHandler(d.powerMode.usesFuel() ? d.power.fuelSlots : 0);
        this.upgradeInv = new UpgradeHandler(d.upgrades.slots);
        inTanks.clear();
        outTanks.clear();
        for (int i = 0; i < d.machine.fluidInputs; i++) inTanks.add(new Tank(d.machine.tankCapacity));
        for (int i = 0; i < d.machine.fluidOutputs; i++) outTanks.add(new Tank(d.machine.tankCapacity));
        this.energy = new MachineEnergy(d.powerMode.usesEnergy() ? d.machine.energyCapacity : 0, d.machine.energyMaxReceive, this::markDirty);
        this.itemView = new ItemView();
        this.fluidView = new FluidView();
        this.statsDirty = true;
    }

    private class Handler extends ItemStackHandler {
        Handler(int size) { super(size); }
        @Override protected void onContentsChanged(int slot) { markDirty(); }
    }

    /** Accepts only items that burn in this machine. */
    private class FuelHandler extends Handler {
        FuelHandler(int size) { super(size); }

        @Nonnull
        @Override
        public ItemStack insertItem(int slot, @Nonnull ItemStack stack, boolean simulate) {
            if (def == null || !FuelRegistry.isFuel(def, stack)) return stack;
            return super.insertItem(slot, stack, simulate);
        }
    }

    /** Accepts only this machine's upgrade items, limited to upgrades.stack_limit per slot. */
    private class UpgradeHandler extends Handler {
        UpgradeHandler(int size) { super(size); }

        @Nonnull
        @Override
        public ItemStack insertItem(int slot, @Nonnull ItemStack stack, boolean simulate) {
            if (def == null || !UpgradeRegistry.isUpgrade(def, stack)) return stack;
            return super.insertItem(slot, stack, simulate);
        }

        @Override
        public int getSlotLimit(int slot) { return def != null ? def.upgrades.stackLimit : 1; }

        @Override
        protected void onContentsChanged(int slot) {
            statsDirty = true;
            super.onContentsChanged(slot);
        }
    }

    private class Tank extends FluidTank {
        Tank(int capacity) { super(capacity); }
        @Override protected void onContentsChanged() { markDirty(); }
    }

    // ------------------------------------------------------------------ IWSMBMachine

    @Override public MachineDefinition getDefinition() { return def; }
    @Override public boolean isFormed() { return formed; }
    @Override public ItemStackHandler getInputInventory() { return inputs; }
    @Override public ItemStackHandler getOutputInventory() { return outputs; }
    @Override public ItemStackHandler getFuelInventory() { return fuel; }
    public ItemStackHandler getUpgradeInventory() { return upgradeInv; }
    @Override public List<FluidTank> getInputTanks() { return inTanks; }
    @Override public List<FluidTank> getOutputTanks() { return outTanks; }
    @Override public MachineEnergy getEnergyStorage() { return energy; }

    @Override
    public UpgradeStats getUpgradeStats() {
        if (def == null) return UpgradeStats.NONE;
        if (statsDirty) {
            stats = UpgradeRegistry.compute(def, upgradeInv);
            statsDirty = false;
        }
        return stats;
    }

    public IMachineBehavior getBehavior() { return behavior; }
    public int getProgress() { return progress; }
    public int getMaxProgress() { return maxProgress; }
    public int getBurnTime() { return burnTime; }
    public int getBurnTotal() { return burnTotal; }
    public MachineStatus getStatus() { return status; }
    public EnumFacing getStructureFacing() { return structureFacing; }
    public String getCurrentRecipeId() { return currentRecipe; }
    public void setProgress(int p) { progress = p; }
    public void setMaxProgress(int p) { maxProgress = p; }
    public void setCurrentRecipeId(String id) { currentRecipe = id == null ? "" : id; }
    public void setStatus(MachineStatus s) { status = s; }

    /** Adds fractional progress (upgrades can make a machine faster or slower than 1 per tick). */
    public void addProgress(double speed) {
        progressAcc += speed;
        int whole = (int) progressAcc;
        progressAcc -= whole;
        progress += whole;
    }

    public void resetProgress() {
        progress = 0;
        progressAcc = 0;
        currentRecipe = "";
    }

    /** True while a fuel item is burning, or when a new one could be lit from the fuel slots (and was). */
    public boolean ensureBurning() {
        if (burnTime > 0) return true;
        for (int i = 0; i < fuel.getSlots(); i++) {
            ItemStack s = fuel.getStackInSlot(i);
            int bt = FuelRegistry.burnTime(def, s);
            if (bt > 0) {
                ItemStack rest = s.copy();
                rest.shrink(1);
                if (rest.isEmpty() && s.getItem().hasContainerItem(s)) rest = s.getItem().getContainerItem(s);
                fuel.setStackInSlot(i, rest);
                burnTime = bt;
                burnTotal = bt;
                markDirty();
                return true;
            }
        }
        return false;
    }

    /** Uses up burn ticks (fractions accumulate). */
    public void burn(double amount) {
        fuelAcc += amount;
        int whole = (int) fuelAcc;
        if (whole > 0) {
            fuelAcc -= whole;
            burnTime = Math.max(0, burnTime - whole);
        }
    }

    // ------------------------------------------------------------------ ticking / structure

    @Override
    public void update() {
        if (world == null || world.isRemote || def == null) return;
        int interval = def.machine.checkInterval > 0 ? def.machine.checkInterval : WSMBConfig.structureCheckInterval;
        if (tickCount++ % interval == 0) {
            checkStructure();
        }
        if (formed) {
            MachineProcessor.tick(this);
        } else {
            status = MachineStatus.UNFORMED;
            if (progress != 0) resetProgress();
        }
    }

    /** Re-validates the multiblock and updates the formed blockstate. Server side only. */
    @Nullable
    public StructureValidator.Result checkStructure() {
        if (world == null || world.isRemote || def == null) return null;
        IBlockState state = world.getBlockState(pos);
        Block block = state.getBlock();
        if (!(block instanceof BlockController)) return null;
        StructureValidator.Result r = StructureValidator.validate(world, pos, state.getValue(BlockController.FACING), def.structure, block);
        if (r.status == StructureValidator.Status.UNLOADED) return r;
        boolean nowFormed = r.status == StructureValidator.Status.VALID;
        if (nowFormed) {
            structureFacing = r.facing;
            for (BlockPos p : r.positions) {
                if (world.getBlockState(p).getBlock() instanceof BlockPort) {
                    TileEntity t = world.getTileEntity(p);
                    if (t instanceof TilePort) ((TilePort) t).setController(pos);
                }
            }
        }
        if (nowFormed && !formed) {
            formed = true;
            world.setBlockState(pos, state.withProperty(BlockController.FORMED, true), 3);
            if (usesProxies()) assemble(r.positions);
            indexStructure();
            markDirty();
            notifyClients();
            if (WSMBConfig.debug) wsmb.WSMB.LOGGER.info("[wsmb] {} at {} is now FORMED", def.id, pos);
        } else if (!nowFormed && formed) {
            disassemble(null);
            unform();
            if (WSMBConfig.debug) wsmb.WSMB.LOGGER.info("[wsmb] {} at {} is now UNFORMED", def.id, pos);
        } else if (nowFormed) {
            indexStructure();
        }
        return r;
    }

    private void notifyClients() {
        IBlockState s = world.getBlockState(pos);
        world.notifyBlockUpdate(pos, s, s, 3);
    }

    /** Marks the machine unformed (progress is reset, inventories are kept). */
    public void unform() {
        if (world == null || def == null || !formed) return;
        formed = false;
        resetProgress();
        indexStructure();
        if (!world.isRemote) {
            IBlockState s = world.getBlockState(pos);
            if (s.getBlock() instanceof BlockController) world.setBlockState(pos, s.withProperty(BlockController.FORMED, false), 3);
            markDirty();
            notifyClients();
        }
    }

    // ------------------------------------------------------------------ model mode: hidden structure blocks

    public boolean usesProxies() {
        return def != null && def.render.enabled() && def.render.hideStructure;
    }

    public boolean isDisassembling() { return disassembling; }

    /** Swaps the structure blocks for invisible proxies that remember the originals. */
    private void assemble(List<BlockPos> positions) {
        for (BlockPos p : positions) {
            IBlockState original = world.getBlockState(p);
            if (original.getBlock() instanceof BlockProxy) continue;
            TileEntity t = world.getTileEntity(p);
            NBTTagCompound tile = null;
            if (t != null) {
                // only our own ports carry tile data we know how to restore; leave other tile blocks visible
                if (!(t instanceof TilePort)) continue;
                tile = t.writeToNBT(new NBTTagCompound());
            }
            IBlockState proxy = WSMBBlocks.PROXY.getDefaultState();
            world.setBlockState(p, proxy, 2);
            TileEntity nt = world.getTileEntity(p);
            if (nt instanceof TileProxy) {
                ((TileProxy) nt).set(pos, original, tile);
                world.notifyBlockUpdate(p, proxy, proxy, 3);
            }
        }
    }

    /**
     * Puts every original block back. Does not touch the controller block itself.
     * @param exclude a position that is currently being broken and must be left alone
     */
    public void disassemble(@Nullable BlockPos exclude) {
        if (world == null || world.isRemote || def == null || disassembling) return;
        disassembling = true;
        try {
            for (BlockPos p : StructureValidator.positions(pos, structureFacing, def.structure)) {
                if (p.equals(exclude) || !world.isBlockLoaded(p)) continue;
                if (!(world.getBlockState(p).getBlock() instanceof BlockProxy)) continue;
                TileEntity t = world.getTileEntity(p);
                if (!(t instanceof TileProxy)) continue;
                TileProxy tp = (TileProxy) t;
                if (!pos.equals(tp.getControllerPos()) || tp.getOriginalState() == null) continue;
                IBlockState original = tp.getOriginalState();
                NBTTagCompound tile = tp.getOriginalTile();
                world.setBlockState(p, original, 3);
                if (tile != null) {
                    TileEntity nt = world.getTileEntity(p);
                    if (nt != null) {
                        tile.setInteger("x", p.getX());
                        tile.setInteger("y", p.getY());
                        tile.setInteger("z", p.getZ());
                        nt.readFromNBT(tile);
                        nt.markDirty();
                    }
                }
            }
        } finally {
            disassembling = false;
        }
    }

    // ------------------------------------------------------------------ click-to-open index + client sync

    private void indexStructure() {
        if (world == null || def == null) return;
        if (formed) StructureIndex.register(world, pos, StructureValidator.positions(pos, structureFacing, def.structure));
        else StructureIndex.unregister(world, pos);
    }

    @Override
    public void onLoad() {
        if (world != null && world.isRemote) indexStructure();
    }

    @Override
    public void invalidate() {
        super.invalidate();
        if (world != null) StructureIndex.unregister(world, pos);
    }

    @Override
    public void onChunkUnload() {
        if (world != null) StructureIndex.unregister(world, pos);
    }

    /** Slim client sync: only what rendering and click-to-open need. */
    @Override
    public NBTTagCompound getUpdateTag() {
        NBTTagCompound tag = super.writeToNBT(new NBTTagCompound());
        if (def != null) tag.setString("machine", def.id);
        tag.setBoolean("formed", formed);
        tag.setInteger("sfacing", Math.max(0, structureFacing.getHorizontalIndex()));
        return tag;
    }

    @Nullable
    @Override
    public SPacketUpdateTileEntity getUpdatePacket() {
        return new SPacketUpdateTileEntity(pos, 0, getUpdateTag());
    }

    @Override
    public void onDataPacket(NetworkManager net, SPacketUpdateTileEntity pkt) {
        handleUpdateTag(pkt.getNbtCompound());
    }

    @Override
    public void handleUpdateTag(NBTTagCompound tag) {
        if (def == null && tag.hasKey("machine")) {
            MachineDefinition d = MachineRegistry.get(tag.getString("machine"));
            if (d != null) init(d);
        }
        formed = tag.getBoolean("formed");
        structureFacing = EnumFacing.getHorizontal(tag.getInteger("sfacing"));
        if (world != null && world.isRemote) {
            indexStructure();
            world.markBlockRangeForRenderUpdate(pos, pos);
        }
    }

    /** The model can extend far beyond the controller block, so do not frustum-cull on the 1x1x1 box. */
    @SideOnly(Side.CLIENT)
    @Override
    public AxisAlignedBB getRenderBoundingBox() {
        if (def == null || def.structure == null) return super.getRenderBoundingBox();
        int r = Math.max(def.structure.getWidth(), Math.max(def.structure.getDepth(), def.structure.getHeight()));
        return new AxisAlignedBB(pos.add(-r, -r, -r), pos.add(r + 1, r + 1, r + 1));
    }

    @Override
    public boolean shouldRefresh(World world, BlockPos pos, IBlockState oldState, IBlockState newState) {
        return oldState.getBlock() != newState.getBlock();
    }

    public void dropContents() {
        if (world == null || world.isRemote) return;
        for (ItemStackHandler h : new ItemStackHandler[] {inputs, outputs, fuel, upgradeInv}) {
            for (int i = 0; i < h.getSlots(); i++) {
                InventoryHelper.spawnItemStack(world, pos.getX(), pos.getY(), pos.getZ(), h.getStackInSlot(i));
            }
        }
    }

    // ------------------------------------------------------------------ NBT

    @Override
    public NBTTagCompound writeToNBT(NBTTagCompound tag) {
        super.writeToNBT(tag);
        if (def == null) return tag;
        tag.setString("machine", def.id);
        tag.setTag("inputs", inputs.serializeNBT());
        tag.setTag("outputs", outputs.serializeNBT());
        tag.setTag("fuel", fuel.serializeNBT());
        tag.setTag("upgrades", upgradeInv.serializeNBT());
        tag.setTag("tanksIn", writeTanks(inTanks));
        tag.setTag("tanksOut", writeTanks(outTanks));
        tag.setInteger("energy", energy.getEnergyStored());
        tag.setBoolean("formed", formed);
        tag.setInteger("sfacing", Math.max(0, structureFacing.getHorizontalIndex()));
        tag.setInteger("progress", progress);
        tag.setInteger("burnTime", burnTime);
        tag.setInteger("burnTotal", burnTotal);
        tag.setString("recipe", currentRecipe);
        return tag;
    }

    @Override
    public void readFromNBT(NBTTagCompound tag) {
        super.readFromNBT(tag);
        if (def == null && tag.hasKey("machine")) {
            MachineDefinition d = MachineRegistry.get(tag.getString("machine"));
            if (d != null) init(d);
        }
        if (def == null) return;
        copyInto(inputs, tag.getCompoundTag("inputs"));
        copyInto(outputs, tag.getCompoundTag("outputs"));
        copyInto(fuel, tag.getCompoundTag("fuel"));
        copyInto(upgradeInv, tag.getCompoundTag("upgrades"));
        statsDirty = true;
        readTanks(inTanks, tag.getTagList("tanksIn", 10));
        readTanks(outTanks, tag.getTagList("tanksOut", 10));
        energy.set(tag.getInteger("energy"));
        formed = tag.getBoolean("formed");
        structureFacing = EnumFacing.getHorizontal(tag.getInteger("sfacing"));
        progress = tag.getInteger("progress");
        burnTime = tag.getInteger("burnTime");
        burnTotal = tag.getInteger("burnTotal");
        currentRecipe = tag.getString("recipe");
    }

    /** Loads saved stacks into a handler of the CURRENT size (the JSON may have changed since the save). */
    private static void copyInto(ItemStackHandler target, NBTTagCompound saved) {
        ItemStackHandler tmp = new ItemStackHandler();
        tmp.deserializeNBT(saved);
        for (int i = 0; i < Math.min(target.getSlots(), tmp.getSlots()); i++) {
            target.setStackInSlot(i, tmp.getStackInSlot(i));
        }
    }

    private static NBTTagList writeTanks(List<FluidTank> tanks) {
        NBTTagList list = new NBTTagList();
        for (FluidTank t : tanks) list.appendTag(t.writeToNBT(new NBTTagCompound()));
        return list;
    }

    private static void readTanks(List<FluidTank> tanks, NBTTagList list) {
        for (int i = 0; i < tanks.size() && i < list.tagCount(); i++) tanks.get(i).readFromNBT(list.getCompoundTagAt(i));
    }

    // ------------------------------------------------------------------ capabilities

    private boolean hasAutomationItems() {
        return inputs.getSlots() + fuel.getSlots() + outputs.getSlots() > 0;
    }

    @Override
    public boolean hasCapability(@Nonnull Capability<?> capability, @Nullable EnumFacing facing) {
        if (def != null) {
            if (capability == CapabilityItemHandler.ITEM_HANDLER_CAPABILITY) return hasAutomationItems();
            if (capability == CapabilityEnergy.ENERGY) return energy.getMaxEnergyStored() > 0;
            if (capability == CapabilityFluidHandler.FLUID_HANDLER_CAPABILITY) return !inTanks.isEmpty() || !outTanks.isEmpty();
        }
        return super.hasCapability(capability, facing);
    }

    @Nullable
    @Override
    public <T> T getCapability(@Nonnull Capability<T> capability, @Nullable EnumFacing facing) {
        if (def != null) {
            if (capability == CapabilityItemHandler.ITEM_HANDLER_CAPABILITY && hasAutomationItems())
                return CapabilityItemHandler.ITEM_HANDLER_CAPABILITY.cast(itemView);
            if (capability == CapabilityEnergy.ENERGY && energy.getMaxEnergyStored() > 0)
                return CapabilityEnergy.ENERGY.cast(energy);
            if (capability == CapabilityFluidHandler.FLUID_HANDLER_CAPABILITY && (!inTanks.isEmpty() || !outTanks.isEmpty()))
                return CapabilityFluidHandler.FLUID_HANDLER_CAPABILITY.cast(fluidView);
        }
        return super.getCapability(capability, facing);
    }

    /**
     * What hoppers, pipes and ports see: slots = [inputs][fuel][outputs].
     * Insert into inputs and fuel, extract from outputs. UPGRADE SLOTS ARE NOT HERE, so automation can never touch them.
     */
    private class ItemView implements IItemHandler {
        private int ni() { return inputs.getSlots(); }
        private int nf() { return fuel.getSlots(); }

        @Override public int getSlots() { return ni() + nf() + outputs.getSlots(); }

        @Nonnull
        @Override
        public ItemStack getStackInSlot(int slot) {
            if (slot < ni()) return inputs.getStackInSlot(slot);
            if (slot < ni() + nf()) return fuel.getStackInSlot(slot - ni());
            return outputs.getStackInSlot(slot - ni() - nf());
        }

        @Nonnull
        @Override
        public ItemStack insertItem(int slot, @Nonnull ItemStack stack, boolean simulate) {
            if (slot < ni()) return inputs.insertItem(slot, stack, simulate);
            if (slot < ni() + nf()) return fuel.insertItem(slot - ni(), stack, simulate);
            return stack;
        }

        @Nonnull
        @Override
        public ItemStack extractItem(int slot, int amount, boolean simulate) {
            return slot >= ni() + nf() ? outputs.extractItem(slot - ni() - nf(), amount, simulate) : ItemStack.EMPTY;
        }

        @Override
        public int getSlotLimit(int slot) {
            if (slot < ni()) return inputs.getSlotLimit(slot);
            if (slot < ni() + nf()) return fuel.getSlotLimit(slot - ni());
            return outputs.getSlotLimit(slot - ni() - nf());
        }
    }

    /** Automation view: fill input tanks, drain output tanks. */
    private class FluidView implements IFluidHandler {
        @Override
        public IFluidTankProperties[] getTankProperties() {
            List<IFluidTankProperties> list = new ArrayList<>();
            for (FluidTank t : inTanks) list.add(new FluidTankProperties(t.getFluid(), t.getCapacity(), true, false));
            for (FluidTank t : outTanks) list.add(new FluidTankProperties(t.getFluid(), t.getCapacity(), false, true));
            return list.toArray(new IFluidTankProperties[0]);
        }

        @Override
        public int fill(FluidStack resource, boolean doFill) {
            if (resource == null || resource.amount <= 0) return 0;
            for (FluidTank t : inTanks) {
                if (t.getFluidAmount() > 0 && t.getFluid().isFluidEqual(resource)) {
                    int f = t.fillInternal(resource, doFill);
                    if (f > 0) return f;
                }
            }
            for (FluidTank t : inTanks) {
                if (t.getFluidAmount() == 0) {
                    int f = t.fillInternal(resource, doFill);
                    if (f > 0) return f;
                }
            }
            return 0;
        }

        @Nullable
        @Override
        public FluidStack drain(FluidStack resource, boolean doDrain) {
            if (resource == null) return null;
            for (FluidTank t : outTanks) {
                if (t.getFluid() != null && t.getFluid().isFluidEqual(resource)) return t.drainInternal(resource.amount, doDrain);
            }
            return null;
        }

        @Nullable
        @Override
        public FluidStack drain(int maxDrain, boolean doDrain) {
            for (FluidTank t : outTanks) {
                if (t.getFluidAmount() > 0) return t.drainInternal(maxDrain, doDrain);
            }
            return null;
        }
    }
}
