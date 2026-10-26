package wsmb.gui;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.InventoryPlayer;
import net.minecraft.inventory.Container;
import net.minecraft.inventory.IContainerListener;
import net.minecraft.inventory.Slot;
import net.minecraft.item.ItemStack;
import net.minecraftforge.fluids.Fluid;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.fluids.FluidTank;
import net.minecraftforge.items.SlotItemHandler;
import net.minecraftforge.oredict.OreDictionary;
import wsmb.api.IMachineRecipe;
import wsmb.config.MachineDefinition;
import wsmb.machine.FuelRegistry;
import wsmb.machine.MachineStatus;
import wsmb.machine.TileEntityMachine;
import wsmb.machine.UpgradeRegistry;
import wsmb.registry.MachineRecipeRegistry;

/**
 * Generic container. Slot order: item inputs, item outputs, fuel, upgrades, player inventory (27), hotbar (9).
 * Progress, energy, burn time, status and tank contents are mirrored to the client as 32 bit values
 * (each sent as two 16 bit halves because the vanilla window-property packet only carries shorts).
 */
public class MachineContainer extends Container {
    public static final int V_PROGRESS = 0, V_MAX = 1, V_ENERGY = 2, V_ENERGY_CAP = 3, V_STATUS = 4, V_FORMED = 5,
            V_BURN = 6, V_BURN_TOTAL = 7, V_TANKS = 8;

    public final TileEntityMachine te;
    public final MachineDefinition def;
    private final int inputCount, outputCount, fuelCount, upgradeCount;
    private final int fuelStart, upgradeStart, playerStart;
    private final int[] server;
    private final int[] sent;
    private final int[] client;

    public MachineContainer(InventoryPlayer playerInv, TileEntityMachine te) {
        this.te = te;
        this.def = te.getDefinition();
        this.inputCount = def.machine.itemInputs;
        this.outputCount = def.machine.itemOutputs;
        this.fuelCount = te.getFuelInventory().getSlots();
        this.upgradeCount = te.getUpgradeInventory().getSlots();
        this.fuelStart = inputCount + outputCount;
        this.upgradeStart = fuelStart + fuelCount;
        this.playerStart = upgradeStart + upgradeCount;
        int values = V_TANKS + 3 * (def.machine.fluidInputs + def.machine.fluidOutputs);
        server = new int[values];
        sent = new int[values];
        client = new int[values];
        Arrays.fill(sent, Integer.MIN_VALUE);

        for (int i = 0; i < inputCount; i++) {
            MachineDefinition.Slot p = def.gui.itemInputs.get(i);
            addSlotToContainer(new SlotItemHandler(te.getInputInventory(), i, p.x, p.y));
        }
        for (int i = 0; i < outputCount; i++) {
            MachineDefinition.Slot p = def.gui.itemOutputs.get(i);
            addSlotToContainer(new SlotItemHandler(te.getOutputInventory(), i, p.x, p.y) {
                @Override
                public boolean isItemValid(ItemStack stack) { return false; }
            });
        }
        for (int i = 0; i < fuelCount; i++) {
            MachineDefinition.Slot p = def.gui.fuelSlots.get(i);
            addSlotToContainer(new SlotItemHandler(te.getFuelInventory(), i, p.x, p.y));
        }
        for (int i = 0; i < upgradeCount; i++) {
            MachineDefinition.Slot p = def.gui.upgradeSlots.get(i);
            addSlotToContainer(new SlotItemHandler(te.getUpgradeInventory(), i, p.x, p.y));
        }
        int px = def.gui.playerInventoryX;
        int py = def.gui.playerInventoryY;
        for (int row = 0; row < 3; row++)
            for (int col = 0; col < 9; col++)
                addSlotToContainer(new Slot(playerInv, col + row * 9 + 9, px + col * 18, py + row * 18));
        for (int col = 0; col < 9; col++)
            addSlotToContainer(new Slot(playerInv, col, px + col * 18, py + 58));
    }

    public int getInputCount() { return inputCount; }
    public int getOutputCount() { return outputCount; }
    public int getFuelStart() { return fuelStart; }
    public int getFuelCount() { return fuelCount; }
    public int getUpgradeStart() { return upgradeStart; }
    public int getUpgradeCount() { return upgradeCount; }

    // ----------------------------------------------------------------- sync

    private void refreshServerValues() {
        server[V_PROGRESS] = te.getProgress();
        server[V_MAX] = te.getMaxProgress();
        server[V_ENERGY] = te.getEnergyStorage().getEnergyStored();
        server[V_ENERGY_CAP] = te.getEnergyStorage().getMaxEnergyStored();
        server[V_STATUS] = te.getStatus().ordinal();
        server[V_FORMED] = te.isFormed() ? 1 : 0;
        server[V_BURN] = te.getBurnTime();
        server[V_BURN_TOTAL] = te.getBurnTotal();
        int k = V_TANKS;
        List<FluidTank> all = new ArrayList<>(te.getInputTanks());
        all.addAll(te.getOutputTanks());
        for (FluidTank t : all) {
            FluidStack f = t.getFluid();
            server[k++] = FluidSync.id(f);
            server[k++] = f == null ? 0 : f.amount;
            server[k++] = t.getCapacity();
        }
    }

    @Override
    public void addListener(IContainerListener listener) {
        Arrays.fill(sent, Integer.MIN_VALUE);
        super.addListener(listener);
    }

    @Override
    public void detectAndSendChanges() {
        super.detectAndSendChanges();
        if (te.getWorld() == null || te.getWorld().isRemote) return;
        refreshServerValues();
        for (int i = 0; i < server.length; i++) {
            if (server[i] != sent[i]) {
                for (IContainerListener l : listeners) {
                    l.sendWindowProperty(this, i * 2, server[i] & 0xFFFF);
                    l.sendWindowProperty(this, i * 2 + 1, server[i] >>> 16);
                }
                sent[i] = server[i];
            }
        }
    }

    @Override
    public void updateProgressBar(int id, int data) {
        int idx = id >> 1;
        if (idx < 0 || idx >= client.length) return;
        if ((id & 1) == 0) client[idx] = (client[idx] & 0xFFFF0000) | (data & 0xFFFF);
        else client[idx] = (client[idx] & 0xFFFF) | (data << 16);
    }

    public int getProgress() { return client[V_PROGRESS]; }
    public int getMaxProgress() { return client[V_MAX]; }
    public int getEnergy() { return client[V_ENERGY]; }
    public int getEnergyCapacity() { return client[V_ENERGY_CAP]; }
    public int getBurnTime() { return client[V_BURN]; }
    public int getBurnTotal() { return client[V_BURN_TOTAL]; }
    public MachineStatus getStatus() { return MachineStatus.byIndex(client[V_STATUS]); }
    public boolean isFormedClient() { return client[V_FORMED] != 0; }

    /** @param tank index over input tanks first, then output tanks */
    @Nullable
    public FluidStack getTankFluid(int tank) {
        int k = V_TANKS + tank * 3;
        if (k + 2 >= client.length) return null;
        Fluid f = FluidSync.fluid(client[k]);
        int amount = client[k + 1];
        return f == null || amount <= 0 ? null : new FluidStack(f, amount);
    }

    public int getTankCapacity(int tank) {
        int k = V_TANKS + tank * 3 + 2;
        return k < client.length ? Math.max(1, client[k]) : 1;
    }

    // ----------------------------------------------------------------- interaction

    @Override
    public boolean canInteractWith(EntityPlayer player) {
        return !te.isInvalid() && player.getDistanceSq(te.getPos().getX() + 0.5, te.getPos().getY() + 0.5, te.getPos().getZ() + 0.5) <= 64.0;
    }

    /** True when any recipe of this machine takes the stack as an ingredient (used to route shift-clicks). */
    private boolean isRecipeIngredient(ItemStack stack) {
        for (IMachineRecipe r : MachineRecipeRegistry.getRecipes(def.id)) {
            for (List<ItemStack> alternatives : r.getDisplayItemInputs()) {
                for (ItemStack alt : alternatives) {
                    if (OreDictionary.itemMatches(alt, stack, false)) return true;
                }
            }
        }
        return false;
    }

    @Override
    public ItemStack transferStackInSlot(EntityPlayer player, int index) {
        ItemStack result = ItemStack.EMPTY;
        Slot slot = inventorySlots.get(index);
        if (slot != null && slot.getHasStack()) {
            ItemStack stack = slot.getStack();
            result = stack.copy();
            int total = inventorySlots.size();
            if (index < playerStart) {
                if (!mergeItemStack(stack, playerStart, total, true)) return ItemStack.EMPTY;
                slot.onSlotChange(stack, result);
            } else {
                boolean moved = false;
                if (upgradeCount > 0 && UpgradeRegistry.isUpgrade(def, stack)) {
                    moved = mergeItemStack(stack, upgradeStart, playerStart, false);
                }
                if (!moved && fuelCount > 0 && FuelRegistry.isFuel(def, stack) && !isRecipeIngredient(stack)) {
                    moved = mergeItemStack(stack, fuelStart, upgradeStart, false);
                }
                if (!moved && inputCount > 0) {
                    moved = mergeItemStack(stack, 0, inputCount, false);
                }
                if (!moved && fuelCount > 0 && FuelRegistry.isFuel(def, stack)) {
                    moved = mergeItemStack(stack, fuelStart, upgradeStart, false);
                }
                if (!moved) {
                    if (index < playerStart + 27) {
                        if (!mergeItemStack(stack, playerStart + 27, total, false)) return ItemStack.EMPTY;
                    } else if (!mergeItemStack(stack, playerStart, playerStart + 27, false)) {
                        return ItemStack.EMPTY;
                    }
                }
            }
            if (stack.isEmpty()) slot.putStack(ItemStack.EMPTY);
            else slot.onSlotChanged();
            if (stack.getCount() == result.getCount()) return ItemStack.EMPTY;
            slot.onTake(player, stack);
        }
        return result;
    }
}
