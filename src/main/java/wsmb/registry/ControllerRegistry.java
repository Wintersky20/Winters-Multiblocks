package wsmb.registry;

import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.Map;
import javax.annotation.Nullable;
import wsmb.block.BlockController;

/** machine id -> controller block (filled during the block registry event). */
public final class ControllerRegistry {
    private static final Map<String, BlockController> CONTROLLERS = new LinkedHashMap<>();

    private ControllerRegistry() {}

    public static void put(String machineId, BlockController block) { CONTROLLERS.put(machineId, block); }

    @Nullable
    public static BlockController get(String machineId) { return CONTROLLERS.get(machineId); }

    public static Collection<BlockController> all() { return CONTROLLERS.values(); }
}
