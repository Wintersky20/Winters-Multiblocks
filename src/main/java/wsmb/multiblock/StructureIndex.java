package wsmb.multiblock;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import javax.annotation.Nullable;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

/**
 * Runtime lookup "block position -> controller position" for every formed structure, on both sides.
 * Lets a right click on any structure block find (and open) its machine.
 */
public final class StructureIndex {
    private static final Map<World, Index> WORLDS = Collections.synchronizedMap(new WeakHashMap<World, Index>());

    private static final class Index {
        final Map<Long, BlockPos> byBlock = new HashMap<>();
        final Map<BlockPos, List<Long>> byController = new HashMap<>();
    }

    private StructureIndex() {}

    private static Index index(World w) {
        synchronized (WORLDS) {
            Index i = WORLDS.get(w);
            if (i == null) {
                i = new Index();
                WORLDS.put(w, i);
            }
            return i;
        }
    }

    public static void register(World w, BlockPos controller, Collection<BlockPos> blocks) {
        Index i = index(w);
        BlockPos c = controller.toImmutable();
        synchronized (i) {
            removeLocked(i, c);
            List<Long> keys = new ArrayList<>(blocks.size());
            for (BlockPos p : blocks) {
                long k = p.toLong();
                i.byBlock.put(k, c);
                keys.add(k);
            }
            i.byController.put(c, keys);
        }
    }

    public static void unregister(World w, BlockPos controller) {
        Index i = index(w);
        synchronized (i) {
            removeLocked(i, controller.toImmutable());
        }
    }

    private static void removeLocked(Index i, BlockPos c) {
        List<Long> old = i.byController.remove(c);
        if (old != null) {
            for (Long k : old) {
                BlockPos owner = i.byBlock.get(k);
                if (c.equals(owner)) i.byBlock.remove(k);
            }
        }
    }

    @Nullable
    public static BlockPos find(World w, BlockPos p) {
        Index i = index(w);
        synchronized (i) {
            return i.byBlock.get(p.toLong());
        }
    }
}
