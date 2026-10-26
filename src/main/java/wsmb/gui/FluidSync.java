package wsmb.gui;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraftforge.fluids.Fluid;
import net.minecraftforge.fluids.FluidRegistry;
import net.minecraftforge.fluids.FluidStack;

/** Maps fluids to small ints (index in the sorted fluid name list) so they fit container sync values. */
public final class FluidSync {
    private static List<String> names;

    private FluidSync() {}

    private static synchronized List<String> names() {
        if (names == null || names.size() != FluidRegistry.getRegisteredFluids().size()) {
            names = new ArrayList<>(FluidRegistry.getRegisteredFluids().keySet());
            Collections.sort(names);
        }
        return names;
    }

    public static int id(@Nullable FluidStack fs) {
        return fs == null ? -1 : names().indexOf(fs.getFluid().getName());
    }

    @Nullable
    public static Fluid fluid(int id) {
        List<String> n = names();
        return id >= 0 && id < n.size() ? FluidRegistry.getFluid(n.get(id)) : null;
    }
}
