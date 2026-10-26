package wsmb.api;

import java.util.List;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraftforge.fluids.FluidTank;
import net.minecraftforge.items.IItemHandlerModifiable;
import wsmb.config.MachineDefinition;
import wsmb.machine.MachineEnergy;
import wsmb.machine.UpgradeStats;

/** Read/write view of a running machine, handed to behaviors and recipes. */
public interface IWSMBMachine {
    MachineDefinition getDefinition();
    World getWorld();
    BlockPos getPos();
    boolean isFormed();
    IItemHandlerModifiable getInputInventory();
    IItemHandlerModifiable getOutputInventory();
    List<FluidTank> getInputTanks();
    List<FluidTank> getOutputTanks();
    MachineEnergy getEnergyStorage();
    /** Solid fuel slots (empty handler when the machine does not burn fuel). */
    IItemHandlerModifiable getFuelInventory();
    /** Combined effect of the upgrade slots (never null). */
    UpgradeStats getUpgradeStats();
}
