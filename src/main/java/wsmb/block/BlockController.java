package wsmb.block;

import javax.annotation.Nullable;
import net.minecraft.block.Block;
import net.minecraft.block.BlockHorizontal;
import net.minecraft.block.SoundType;
import net.minecraft.block.material.Material;
import net.minecraft.block.properties.PropertyBool;
import net.minecraft.block.properties.PropertyDirection;
import net.minecraft.block.state.BlockStateContainer;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.EnumBlockRenderType;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumHand;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.text.TextComponentString;
import net.minecraft.world.World;
import wsmb.WSMB;
import wsmb.config.MachineDefinition;
import wsmb.config.WSMBConfig;
import wsmb.machine.TileEntityMachine;
import wsmb.multiblock.StructureValidator;

/** One instance per machine definition. Front texture lights up while the structure is formed. */
public class BlockController extends Block {
    public static final PropertyDirection FACING = BlockHorizontal.FACING;
    public static final PropertyBool FORMED = PropertyBool.create("formed");

    private final MachineDefinition def;

    public BlockController(MachineDefinition def) {
        super(Material.IRON);
        this.def = def;
        setRegistryName(WSMB.MODID, def.controllerName());
        setUnlocalizedName("wsmb.controller." + def.id);
        setHardness(def.controller.hardness);
        setResistance(def.controller.resistance);
        setLightLevel(Math.max(0, Math.min(15, def.controller.lightLevel)) / 15.0F);
        setSoundType(SoundType.METAL);
        setHarvestLevel("pickaxe", 1);
        setCreativeTab(WSMB.TAB);
        setDefaultState(blockState.getBaseState().withProperty(FACING, EnumFacing.NORTH).withProperty(FORMED, false));
    }

    public MachineDefinition getDefinition() { return def; }

    @Override
    public String getLocalizedName() { return def.displayName; }

    @Override
    protected BlockStateContainer createBlockState() { return new BlockStateContainer(this, FACING, FORMED); }

    @Override
    public IBlockState getStateFromMeta(int meta) {
        return getDefaultState().withProperty(FACING, EnumFacing.getHorizontal(meta & 3)).withProperty(FORMED, (meta & 4) != 0);
    }

    @Override
    public int getMetaFromState(IBlockState state) {
        return state.getValue(FACING).getHorizontalIndex() | (state.getValue(FORMED) ? 4 : 0);
    }

    @Override
    public IBlockState getStateForPlacement(World world, BlockPos pos, EnumFacing facing, float hitX, float hitY, float hitZ,
                                            int meta, EntityLivingBase placer) {
        return getDefaultState().withProperty(FACING, placer.getHorizontalFacing().getOpposite()).withProperty(FORMED, false);
    }

    @Override
    public boolean hasTileEntity(IBlockState state) { return true; }

    @Nullable
    @Override
    public TileEntity createTileEntity(World world, IBlockState state) {
        TileEntityMachine te = new TileEntityMachine();
        te.init(def);
        return te;
    }

    @Override
    public boolean onBlockActivated(World world, BlockPos pos, IBlockState state, EntityPlayer player, EnumHand hand,
                                    EnumFacing facing, float hitX, float hitY, float hitZ) {
        if (world.isRemote) return true;
        TileEntity t = world.getTileEntity(pos);
        if (!(t instanceof TileEntityMachine)) return false;
        TileEntityMachine machine = (TileEntityMachine) t;
        StructureValidator.Result r = machine.checkStructure();
        if (!machine.isFormed()) {
            if (WSMBConfig.structureMessages && r != null) {
                player.sendStatusMessage(new TextComponentString(r.status == StructureValidator.Status.UNLOADED
                        ? "Structure is partly unloaded." : "Structure incomplete: " + r.message), false);
            }
            return true;
        }
        player.openGui(WSMB.instance, 0, world, pos.getX(), pos.getY(), pos.getZ());
        return true;
    }

    /** With a 3D model the controller block itself is not drawn while formed; the TESR draws the whole machine. */
    @Override
    public EnumBlockRenderType getRenderType(IBlockState state) {
        if (def.render.enabled() && !def.render.failed && state.getValue(FORMED)) return EnumBlockRenderType.ENTITYBLOCK_ANIMATED;
        return EnumBlockRenderType.MODEL;
    }

    @Override
    public void breakBlock(World world, BlockPos pos, IBlockState state) {
        TileEntity te = world.getTileEntity(pos);
        if (te instanceof TileEntityMachine) {
            ((TileEntityMachine) te).disassemble(null);
            ((TileEntityMachine) te).dropContents();
        }
        super.breakBlock(world, pos, state);
    }
}
