package wsmb.machine;

import net.minecraftforge.energy.IEnergyStorage;

/** Receive-only FE buffer. The machine itself drains it through {@link #consume(int)}. */
public class MachineEnergy implements IEnergyStorage {
    private int energy;
    private final int capacity;
    private final int maxReceive;
    private final Runnable onChange;

    public MachineEnergy(int capacity, int maxReceive, Runnable onChange) {
        this.capacity = Math.max(0, capacity);
        this.maxReceive = Math.max(0, maxReceive);
        this.onChange = onChange;
    }

    @Override
    public int receiveEnergy(int max, boolean simulate) {
        int r = Math.min(capacity - energy, Math.min(maxReceive, max));
        if (r > 0 && !simulate) {
            energy += r;
            onChange.run();
        }
        return Math.max(r, 0);
    }

    @Override public int extractEnergy(int max, boolean simulate) { return 0; }
    @Override public int getEnergyStored() { return energy; }
    @Override public int getMaxEnergyStored() { return capacity; }
    @Override public boolean canExtract() { return false; }
    @Override public boolean canReceive() { return capacity > 0 && maxReceive > 0; }

    public void consume(int amount) { energy = Math.max(0, energy - amount); }

    public void set(int value) { energy = Math.max(0, Math.min(capacity, value)); }
}
