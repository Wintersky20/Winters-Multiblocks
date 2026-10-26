package wsmb.recipe;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import net.minecraft.item.ItemStack;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.fluids.FluidTank;
import net.minecraftforge.items.IItemHandlerModifiable;
import net.minecraftforge.items.ItemHandlerHelper;
import wsmb.api.IMachineRecipe;
import wsmb.api.IWSMBMachine;
import wsmb.config.MachineDefinition;
import wsmb.registry.MachineRegistry;

/** Standard item + fluid recipe used by JSON and script recipes. */
public class MachineRecipe implements IMachineRecipe {
    private static final AtomicInteger COUNTER = new AtomicInteger();

    private final String id;
    private final String machineId;
    private final List<ItemInput> inputs;
    private final List<ItemStack> outputs;
    private final List<FluidStack> fluidIn;
    private final List<FluidStack> fluidOut;
    private final int duration;
    private final int energyPerTick;

    private MachineRecipe(Builder b) {
        this.machineId = b.machineId;
        this.inputs = Collections.unmodifiableList(new ArrayList<>(b.inputs));
        this.outputs = Collections.unmodifiableList(new ArrayList<>(b.outputs));
        this.fluidIn = Collections.unmodifiableList(new ArrayList<>(b.fluidIn));
        this.fluidOut = Collections.unmodifiableList(new ArrayList<>(b.fluidOut));
        MachineDefinition def = MachineRegistry.get(b.machineId);
        this.duration = b.duration > 0 ? b.duration : (def != null ? def.machine.defaultDuration : 100);
        this.energyPerTick = b.energyPerTick;
        this.id = b.id != null && !b.id.trim().isEmpty() ? b.id.trim() : autoId();
    }

    private String autoId() {
        String base = "recipe";
        if (!outputs.isEmpty() && !outputs.get(0).isEmpty() && outputs.get(0).getItem().getRegistryName() != null) {
            base = outputs.get(0).getItem().getRegistryName().getResourcePath();
        } else if (!fluidOut.isEmpty()) {
            base = fluidOut.get(0).getFluid().getName();
        }
        return base + "_" + COUNTER.getAndIncrement();
    }

    public static Builder builder(String machineId) { return new Builder(machineId); }

    @Override public String getId() { return id; }
    @Override public String getMachineId() { return machineId; }
    @Override public int getDuration() { return duration; }
    @Override public int getEnergyPerTick() { return energyPerTick; }

    public List<ItemInput> getInputs() { return inputs; }
    public List<ItemStack> getOutputs() { return outputs; }

    /** @return validation errors, empty when the recipe is usable. */
    public List<String> validate() {
        List<String> errors = new ArrayList<>();
        MachineDefinition d = MachineRegistry.get(machineId);
        if (d == null) {
            errors.add("unknown machine '" + machineId + "'");
        } else {
            if (inputs.size() > d.machine.itemInputs) errors.add(inputs.size() + " item inputs but the machine has " + d.machine.itemInputs + " input slots");
            if (outputs.size() > d.machine.itemOutputs) errors.add(outputs.size() + " item outputs but the machine has " + d.machine.itemOutputs + " output slots");
            if (fluidIn.size() > d.machine.fluidInputs) errors.add(fluidIn.size() + " fluid inputs but the machine has " + d.machine.fluidInputs + " input tanks");
            if (fluidOut.size() > d.machine.fluidOutputs) errors.add(fluidOut.size() + " fluid outputs but the machine has " + d.machine.fluidOutputs + " output tanks");
            for (FluidStack f : fluidIn) if (f.amount > d.machine.tankCapacity) errors.add("fluid input " + f.getFluid().getName() + " exceeds the tank capacity");
            for (FluidStack f : fluidOut) if (f.amount > d.machine.tankCapacity) errors.add("fluid output " + f.getFluid().getName() + " exceeds the tank capacity");
        }
        if (inputs.isEmpty() && fluidIn.isEmpty()) errors.add("recipe has no inputs");
        if (outputs.isEmpty() && fluidOut.isEmpty()) errors.add("recipe has no outputs");
        for (ItemStack s : outputs) if (s.isEmpty()) errors.add("an output item is empty");
        for (ItemInput in : inputs) if (in.getDisplayStacks().isEmpty()) errors.add("an item input matches nothing (unknown ore dictionary entry?)");
        return errors;
    }

    // ---------------------------------------------------------------- matching

    @Override
    public boolean matches(IWSMBMachine m) {
        return takeItems(m.getInputInventory(), true) && takeFluids(m.getInputTanks(), true);
    }

    @Override
    public boolean canOutput(IWSMBMachine m) {
        return canFitItems(m.getOutputInventory(), effectiveOutputs(m, true))
                && canFitFluids(m.getOutputTanks(), effectiveFluidOutputs(m));
    }

    /** Item outputs after the output upgrade. worstCase = round fractions up (used to check there is room). */
    private List<ItemStack> effectiveOutputs(IWSMBMachine m, boolean worstCase) {
        double mult = m.getUpgradeStats().output;
        List<ItemStack> list = new ArrayList<>();
        for (ItemStack out : outputs) {
            double total = out.getCount() * mult;
            int count = (int) Math.floor(total + 1e-9);
            double frac = total - count;
            if (frac > 1e-6) {
                if (worstCase) count++;
                else if (m.getWorld() != null && m.getWorld().rand.nextDouble() < frac) count++;
            }
            if (count > 0) {
                ItemStack c = out.copy();
                c.setCount(count);
                list.add(c);
            }
        }
        return list;
    }

    private List<FluidStack> effectiveFluidOutputs(IWSMBMachine m) {
        double mult = m.getUpgradeStats().output;
        List<FluidStack> list = new ArrayList<>();
        for (FluidStack f : fluidOut) {
            int amount = (int) Math.floor(f.amount * mult + 1e-9);
            if (amount > 0) {
                FluidStack c = f.copy();
                c.amount = amount;
                list.add(c);
            }
        }
        return list;
    }

    @Override
    public void consumeInputs(IWSMBMachine m) {
        takeItems(m.getInputInventory(), false);
        takeFluids(m.getInputTanks(), false);
    }

    @Override
    public void produceOutputs(IWSMBMachine m) {
        for (ItemStack s : effectiveOutputs(m, false)) {
            ItemHandlerHelper.insertItemStacked(m.getOutputInventory(), s.copy(), false);
        }
        for (FluidStack f : effectiveFluidOutputs(m)) {
            for (FluidTank t : m.getOutputTanks()) {
                if (t.fillInternal(f.copy(), false) == f.amount) {
                    t.fillInternal(f.copy(), true);
                    break;
                }
            }
        }
    }

    private boolean takeItems(IItemHandlerModifiable inv, boolean simulate) {
        int n = inv.getSlots();
        int[] orig = new int[n];
        int[] left = new int[n];
        for (int i = 0; i < n; i++) orig[i] = left[i] = inv.getStackInSlot(i).getCount();
        for (ItemInput in : inputs) {
            int need = in.getCount();
            for (int i = 0; i < n && need > 0; i++) {
                if (left[i] > 0 && in.matches(inv.getStackInSlot(i))) {
                    int t = Math.min(left[i], need);
                    left[i] -= t;
                    need -= t;
                }
            }
            if (need > 0) return false;
        }
        if (!simulate) {
            for (int i = 0; i < n; i++) {
                if (left[i] != orig[i]) {
                    ItemStack s = inv.getStackInSlot(i).copy();
                    s.setCount(left[i]);
                    inv.setStackInSlot(i, left[i] <= 0 ? ItemStack.EMPTY : s);
                }
            }
        }
        return true;
    }

    private boolean takeFluids(List<FluidTank> tanks, boolean simulate) {
        int[] left = new int[tanks.size()];
        for (int i = 0; i < left.length; i++) left[i] = tanks.get(i).getFluidAmount();
        for (FluidStack in : fluidIn) {
            int need = in.amount;
            for (int i = 0; i < left.length && need > 0; i++) {
                FluidStack c = tanks.get(i).getFluid();
                if (c != null && left[i] > 0 && c.isFluidEqual(in)) {
                    int t = Math.min(left[i], need);
                    left[i] -= t;
                    need -= t;
                }
            }
            if (need > 0) return false;
        }
        if (!simulate) {
            for (int i = 0; i < left.length; i++) {
                int used = tanks.get(i).getFluidAmount() - left[i];
                if (used > 0) tanks.get(i).drainInternal(used, true);
            }
        }
        return true;
    }

    private boolean canFitItems(IItemHandlerModifiable inv, List<ItemStack> outs) {
        int n = inv.getSlots();
        ItemStack[] copy = new ItemStack[n];
        for (int i = 0; i < n; i++) copy[i] = inv.getStackInSlot(i).copy();
        for (ItemStack out : outs) {
            ItemStack rem = out.copy();
            for (int i = 0; i < n && !rem.isEmpty(); i++) {
                ItemStack s = copy[i];
                if (!s.isEmpty() && ItemHandlerHelper.canItemStacksStack(s, rem)) {
                    int space = Math.min(inv.getSlotLimit(i), s.getMaxStackSize()) - s.getCount();
                    if (space > 0) {
                        int mv = Math.min(space, rem.getCount());
                        s.grow(mv);
                        rem.shrink(mv);
                    }
                }
            }
            for (int i = 0; i < n && !rem.isEmpty(); i++) {
                if (copy[i].isEmpty()) {
                    int mv = Math.min(Math.min(inv.getSlotLimit(i), rem.getMaxStackSize()), rem.getCount());
                    ItemStack p = rem.copy();
                    p.setCount(mv);
                    copy[i] = p;
                    rem.shrink(mv);
                }
            }
            if (!rem.isEmpty()) return false;
        }
        return true;
    }

    private boolean canFitFluids(List<FluidTank> tanks, List<FluidStack> fluids) {
        FluidStack[] content = new FluidStack[tanks.size()];
        int[] amount = new int[tanks.size()];
        for (int i = 0; i < content.length; i++) {
            content[i] = tanks.get(i).getFluid();
            amount[i] = tanks.get(i).getFluidAmount();
        }
        for (FluidStack f : fluids) {
            boolean placed = false;
            for (int i = 0; i < content.length; i++) {
                if ((content[i] == null || amount[i] == 0 || content[i].isFluidEqual(f))
                        && tanks.get(i).getCapacity() - amount[i] >= f.amount) {
                    content[i] = f;
                    amount[i] += f.amount;
                    placed = true;
                    break;
                }
            }
            if (!placed) return false;
        }
        return true;
    }

    // ---------------------------------------------------------------- display

    @Override
    public List<List<ItemStack>> getDisplayItemInputs() {
        List<List<ItemStack>> out = new ArrayList<>();
        for (ItemInput in : inputs) out.add(in.getDisplayStacks());
        return out;
    }

    @Override
    public List<ItemStack> getDisplayItemOutputs() {
        List<ItemStack> out = new ArrayList<>();
        for (ItemStack s : outputs) out.add(s.copy());
        return out;
    }

    @Override public List<FluidStack> getFluidInputs() { return fluidIn; }
    @Override public List<FluidStack> getFluidOutputs() { return fluidOut; }

    // ---------------------------------------------------------------- builder

    public static final class Builder {
        private final String machineId;
        private String id;
        private final List<ItemInput> inputs = new ArrayList<>();
        private final List<ItemStack> outputs = new ArrayList<>();
        private final List<FluidStack> fluidIn = new ArrayList<>();
        private final List<FluidStack> fluidOut = new ArrayList<>();
        private int duration = -1;
        private int energyPerTick = -1;

        private Builder(String machineId) { this.machineId = machineId; }

        public Builder id(String id) { this.id = id; return this; }
        public Builder input(ItemStack stack) { inputs.add(ItemInput.of(stack)); return this; }
        public Builder input(ItemInput input) { inputs.add(input); return this; }
        public Builder ore(String oreName, int count) { inputs.add(ItemInput.ore(oreName, count)); return this; }
        public Builder output(ItemStack stack) { outputs.add(stack.copy()); return this; }
        public Builder fluidInput(FluidStack f) { fluidIn.add(f.copy()); return this; }
        public Builder fluidOutput(FluidStack f) { fluidOut.add(f.copy()); return this; }
        public Builder duration(int ticks) { this.duration = ticks; return this; }
        public Builder energyPerTick(int fe) { this.energyPerTick = fe; return this; }
        public Builder clearInputs() { inputs.clear(); fluidIn.clear(); return this; }
        public Builder clearOutputs() { outputs.clear(); fluidOut.clear(); return this; }

        public MachineRecipe build() { return new MachineRecipe(this); }
    }
}
