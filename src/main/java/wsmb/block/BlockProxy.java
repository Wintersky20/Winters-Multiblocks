package wsmb.block;

import javax.annotation.Nullable;
import net.minecraft.block.Block;
import net.minecraft.block.SoundType;
import net.minecraft.block.material.Material;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.EnumBlockRenderType;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumHand;
import net.minecraft.util.NonNullList;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.RayTraceResult;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;
import wsmb.WSMB;
import wsmb.machine.TileEntityMachine;

/**
 * Invisible stand-in for a structure block while a machine with a 3D model is formed (like Immersive Engineering's
 * dummy blocks). It behaves like the block it replaced: same hardness, same drops, same pick-block.
 * Breaking any proxy dismantles the machine and restores every original block.
 */
public class BlockProxy extends Block {
    public BlockProxy() {
        super(Material.IRON);
        setRegistryName(WSMB.MODID, "structure_proxy");
        setUnlocalizedName("wsmb.structure_proxy");
        setHardness(3.5F);
        setResistance(15.0F);
        setSoundType(SoundType.METAL);
    }

    @Nullable
    private static IBlockState original(IBlockAccess world, BlockPos pos) {
        TileEntity t = world.getTileEntity(pos);
        return t instanceof TileProxy ? ((TileProxy) t).getOriginalState() : null;
    }

    /** Without a position a block can only have a generic name; the real name comes from getPickBlock / the tile entity. */
    @Override public String getLocalizedName() { return net.minecraft.util.text.translation.I18n.translateToLocal("tile.wsmb.structure_proxy.name"); }

    @Override public boolean hasTileEntity(IBlockState state) { return true; }

    @Nullable
    @Override
    public TileEntity createTileEntity(World world, IBlockState state) { return new TileProxy(); }

    @Override public EnumBlockRenderType getRenderType(IBlockState state) { return EnumBlockRenderType.INVISIBLE; }
    @Override public boolean isOpaqueCube(IBlockState state) { return false; }
    @Override public boolean isFullCube(IBlockState state) { return false; }

    @Override
    public AxisAlignedBB getBoundingBox(IBlockState state, IBlockAccess world, BlockPos pos) { return FULL_BLOCK_AABB; }

    @Override
    public float getBlockHardness(IBlockState state, World world, BlockPos pos) {
        IBlockState o = original(world, pos);
        return o != null ? o.getBlockHardness(world, pos) : super.getBlockHardness(state, world, pos);
    }

    @Override
    public boolean canHarvestBlock(IBlockAccess world, BlockPos pos, EntityPlayer player) {
        IBlockState o = original(world, pos);
        if (o == null) return true;
        if (o.getMaterial().isToolNotRequired()) return true;
        ItemStack stack = player.getHeldItemMainhand();
        String tool = o.getBlock().getHarvestTool(o);
        if (stack.isEmpty() || tool == null) return player.canHarvestBlock(o);
        int level = stack.getItem().getHarvestLevel(stack, tool, player, o);
        if (level < 0) return player.canHarvestBlock(o);
        return level >= o.getBlock().getHarvestLevel(o);
    }

    @Override
    public ItemStack getPickBlock(IBlockState state, RayTraceResult target, World world, BlockPos pos, EntityPlayer player) {
        // like Immersive Engineering: pointing at any part of the machine shows (and picks) the controller,
        // so overlays such as Waila/Jade/TOP display the machine's own name
        TileEntity t = world.getTileEntity(pos);
        if (t instanceof TileProxy) {
            BlockPos c = ((TileProxy) t).getControllerPos();
            if (c != null && world.isBlockLoaded(c)) {
                Block cb = world.getBlockState(c).getBlock();
                if (cb instanceof BlockController) return new ItemStack(cb);
            }
        }
        IBlockState o = original(world, pos);
        return o != null ? o.getBlock().getPickBlock(o, target, world, pos, player) : ItemStack.EMPTY;
    }

    @Override
    public void getDrops(NonNullList<ItemStack> drops, IBlockAccess world, BlockPos pos, IBlockState state, int fortune) {
        IBlockState o = original(world, pos);
        if (o != null) o.getBlock().getDrops(drops, world, pos, o, fortune);
    }

    @Override
    public void harvestBlock(World world, EntityPlayer player, BlockPos pos, IBlockState state, @Nullable TileEntity te, ItemStack stack) {
        if (te instanceof TileProxy && ((TileProxy) te).getOriginalState() != null) {
            IBlockState o = ((TileProxy) te).getOriginalState();
            o.getBlock().harvestBlock(world, player, pos, o, null, stack);
            return;
        }
        super.harvestBlock(world, player, pos, state, te, stack);
    }

    @Override
    public boolean onBlockActivated(World world, BlockPos pos, IBlockState state, EntityPlayer player, EnumHand hand,
                                    EnumFacing facing, float hitX, float hitY, float hitZ) {
        TileEntity t = world.getTileEntity(pos);
        if (t instanceof TileProxy) {
            TileEntityMachine m = ((TileProxy) t).getMachine();
            BlockPos c = ((TileProxy) t).getControllerPos();
            if (m != null && c != null && m.isFormed()) {
                if (!world.isRemote) player.openGui(WSMB.instance, 0, world, c.getX(), c.getY(), c.getZ());
                return true;
            }
        }
        return false;
    }

    @Override
    public void breakBlock(World world, BlockPos pos, IBlockState state) {
        if (!world.isRemote) {
            TileEntity t = world.getTileEntity(pos);
            if (t instanceof TileProxy) {
                TileEntityMachine m = ((TileProxy) t).getMachine();
                if (m != null && !m.isDisassembling()) {
                    m.disassemble(pos);
                    m.unform();
                }
            }
        }
        super.breakBlock(world, pos, state);
    }
}
