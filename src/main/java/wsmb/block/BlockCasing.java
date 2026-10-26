package wsmb.block;

import net.minecraft.block.Block;
import net.minecraft.block.SoundType;
import net.minecraft.block.material.Material;
import wsmb.WSMB;

/** Plain structural block usable in any machine legend as "wsmb:machine_casing". */
public class BlockCasing extends Block {
    public BlockCasing() {
        super(Material.IRON);
        setRegistryName(WSMB.MODID, "machine_casing");
        setUnlocalizedName("wsmb.machine_casing");
        setHardness(3.5F);
        setResistance(15.0F);
        setSoundType(SoundType.METAL);
        setHarvestLevel("pickaxe", 1);
        setCreativeTab(WSMB.TAB);
    }
}
