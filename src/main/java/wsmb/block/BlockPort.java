package wsmb.block;

import javax.annotation.Nullable;
import net.minecraft.block.Block;
import net.minecraft.block.SoundType;
import net.minecraft.block.material.Material;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumHand;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import wsmb.WSMB;

/** I/O port: forwards item/fluid/energy capabilities and the GUI to the controller it is linked with. */
public class BlockPort extends Block {
    public BlockPort() {
        super(Material.IRON);
        setRegistryName(WSMB.MODID, "machine_port");
        setUnlocalizedName("wsmb.machine_port");
        setHardness(3.5F);
        setResistance(15.0F);
        setSoundType(SoundType.METAL);
        setHarvestLevel("pickaxe", 1);
        setCreativeTab(WSMB.TAB);
    }

    @Override
    public boolean hasTileEntity(IBlockState state) { return true; }

    @Nullable
    @Override
    public TileEntity createTileEntity(World world, IBlockState state) { return new TilePort(); }

    @Override
    public boolean onBlockActivated(World world, BlockPos pos, IBlockState state, EntityPlayer player, EnumHand hand,
                                    EnumFacing facing, float hitX, float hitY, float hitZ) {
        TileEntity te = world.getTileEntity(pos);
        if (te instanceof TilePort) {
            BlockPos c = ((TilePort) te).getControllerPos();
            if (c != null) {
                if (!world.isRemote) {
                    TileEntity ct = world.getTileEntity(c);
                    if (ct instanceof wsmb.machine.TileEntityMachine && ((wsmb.machine.TileEntityMachine) ct).isFormed()) {
                        player.openGui(WSMB.instance, 0, world, c.getX(), c.getY(), c.getZ());
                    }
                }
                return true;
            }
        }
        return false;
    }
}
