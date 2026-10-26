package wsmb.block;

import net.minecraft.item.ItemBlock;
import net.minecraft.item.ItemStack;

public class ItemBlockController extends ItemBlock {
    private final BlockController controller;

    public ItemBlockController(BlockController block) {
        super(block);
        this.controller = block;
    }

    @Override
    public String getItemStackDisplayName(ItemStack stack) {
        return controller.getDefinition().displayName;
    }
}
