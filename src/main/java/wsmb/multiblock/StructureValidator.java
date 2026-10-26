package wsmb.multiblock;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import net.minecraft.block.Block;
import net.minecraft.block.state.IBlockState;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import wsmb.block.BlockProxy;
import wsmb.block.TileProxy;

/** Stateless structure matching. Public so other mods can reuse it. */
public final class StructureValidator {
    public enum Status { VALID, INVALID, UNLOADED }

    public static final class Result {
        public final Status status;
        public final EnumFacing facing;
        public final List<BlockPos> positions;
        public final BlockPos failPos;
        public final String message;

        private Result(Status status, EnumFacing facing, List<BlockPos> positions, BlockPos failPos, String message) {
            this.status = status; this.facing = facing; this.positions = positions; this.failPos = failPos; this.message = message;
        }

        static Result valid(EnumFacing f, List<BlockPos> p) { return new Result(Status.VALID, f, p, null, "ok"); }
        static Result invalid(EnumFacing f, BlockPos at, String msg) { return new Result(Status.INVALID, f, Collections.<BlockPos>emptyList(), at, msg); }
        static Result unloaded(EnumFacing f) { return new Result(Status.UNLOADED, f, Collections.<BlockPos>emptyList(), null, "part of the structure is not loaded"); }
    }

    private StructureValidator() {}

    /**
     * @param facing the direction the controller front points to (the "front" row of the pattern).
     * @param controllerBlock the block that counts as "controller" in the legend.
     */
    public static Result validate(World world, BlockPos origin, EnumFacing facing, MultiblockDefinition def, Block controllerBlock) {
        if (!def.isAnyOrientation()) {
            return check(world, origin, facing, def, controllerBlock);
        }
        Result firstInvalid = null;
        EnumFacing[] tries = {facing, facing.rotateY(), facing.getOpposite(), facing.rotateYCCW()};
        for (EnumFacing f : tries) {
            Result r = check(world, origin, f, def, controllerBlock);
            if (r.status != Status.INVALID) return r;
            if (firstInvalid == null) firstInvalid = r;
        }
        return firstInvalid;
    }

    /** Pattern coordinates (x right, y up, z towards the front) to a world position. */
    public static BlockPos toWorld(BlockPos origin, EnumFacing facing, MultiblockDefinition def, int x, int y, int z) {
        EnumFacing right = facing.rotateYCCW();
        return origin.offset(right, x - def.getControllerX()).offset(facing, z - def.getControllerZ()).up(y - def.getControllerY());
    }

    /** Every checked (non wildcard, non controller) world position of the structure for a given orientation. */
    public static List<BlockPos> positions(BlockPos origin, EnumFacing facing, MultiblockDefinition def) {
        List<BlockPos> out = new ArrayList<>(def.getEntries().size());
        for (MultiblockDefinition.Entry e : def.getEntries()) out.add(toWorld(origin, facing, def, e.x, e.y, e.z));
        return out;
    }

    private static Result check(World world, BlockPos origin, EnumFacing facing, MultiblockDefinition def, Block controllerBlock) {
        List<BlockPos> positions = new ArrayList<>(def.getEntries().size());
        for (MultiblockDefinition.Entry e : def.getEntries()) {
            BlockPos p = toWorld(origin, facing, def, e.x, e.y, e.z);
            if (!world.isBlockLoaded(p)) return Result.unloaded(facing);
            IBlockState state = world.getBlockState(p);
            if (state.getBlock() instanceof BlockProxy) {
                // a hidden block of THIS machine counts as the block it replaced
                TileEntity t = world.getTileEntity(p);
                if (t instanceof TileProxy && origin.equals(((TileProxy) t).getControllerPos())
                        && ((TileProxy) t).getOriginalState() != null) {
                    state = ((TileProxy) t).getOriginalState();
                }
            }
            boolean ok = false;
            for (BlockSpec spec : e.specs) {
                if (spec.matches(world, p, state, controllerBlock)) { ok = true; break; }
            }
            if (!ok) {
                return Result.invalid(facing, p, "Expected " + e.describe() + " at " + p.getX() + ", " + p.getY() + ", " + p.getZ()
                        + " but found " + state.getBlock().getRegistryName());
            }
            positions.add(p);
        }
        return Result.valid(facing, positions);
    }
}
