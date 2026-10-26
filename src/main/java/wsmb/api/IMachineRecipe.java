package wsmb.api;

import java.util.List;
import net.minecraft.item.ItemStack;
import net.minecraftforge.fluids.FluidStack;

/**
 * A recipe of one machine. Implement this to add custom recipe types; register through
 * {@link WSMBApi#registerRecipe(IMachineRecipe)}. Inputs are only consumed on completion.
 */
public interface IMachineRecipe {
    String getId();
    String getMachineId();
    int getDuration();
    /** FE per tick while processing, or -1 to use the machine's default. */
    int getEnergyPerTick();

    boolean matches(IWSMBMachine machine);
    boolean canOutput(IWSMBMachine machine);
    void consumeInputs(IWSMBMachine machine);
    void produceOutputs(IWSMBMachine machine);

    /** For JEI and script removal. One list of alternatives per input slot. */
    List<List<ItemStack>> getDisplayItemInputs();
    List<ItemStack> getDisplayItemOutputs();
    List<FluidStack> getFluidInputs();
    List<FluidStack> getFluidOutputs();
}
