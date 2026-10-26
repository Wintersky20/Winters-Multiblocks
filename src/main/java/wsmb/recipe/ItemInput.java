package wsmb.recipe;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.function.Predicate;
import java.util.function.Supplier;
import net.minecraft.item.ItemStack;
import net.minecraftforge.oredict.OreDictionary;

/** One item ingredient: a matcher plus a count and a list of stacks for display (JEI). */
public final class ItemInput {
    private final Predicate<ItemStack> test;
    private final Supplier<List<ItemStack>> display;
    private final int count;

    private ItemInput(Predicate<ItemStack> test, Supplier<List<ItemStack>> display, int count) {
        this.test = test;
        this.display = display;
        this.count = Math.max(1, count);
    }

    /** Matches item + metadata (WILDCARD allowed); NBT must match when the reference stack has NBT. */
    public static ItemInput of(ItemStack stack) {
        if (stack == null || stack.isEmpty()) throw new IllegalArgumentException("empty item stack");
        final ItemStack ref = stack.copy();
        final int cnt = Math.max(1, ref.getCount());
        ref.setCount(1);
        final boolean nbt = ref.hasTagCompound();
        return new ItemInput(new Predicate<ItemStack>() {
            @Override
            public boolean test(ItemStack s) {
                if (s.isEmpty() || s.getItem() != ref.getItem()) return false;
                if (ref.getMetadata() != OreDictionary.WILDCARD_VALUE && ref.getMetadata() != s.getMetadata()) return false;
                return !nbt || ItemStack.areItemStackTagsEqual(ref, s);
            }
        }, new Supplier<List<ItemStack>>() {
            @Override
            public List<ItemStack> get() {
                ItemStack c = ref.copy();
                c.setCount(cnt);
                return Collections.singletonList(c);
            }
        }, cnt);
    }

    public static ItemInput ore(final String oreName, int count) {
        return new ItemInput(new Predicate<ItemStack>() {
            @Override
            public boolean test(ItemStack s) {
                if (s.isEmpty()) return false;
                for (int id : OreDictionary.getOreIDs(s)) {
                    if (OreDictionary.getOreName(id).equals(oreName)) return true;
                }
                return false;
            }
        }, new Supplier<List<ItemStack>>() {
            @Override
            public List<ItemStack> get() {
                List<ItemStack> out = new ArrayList<>();
                for (ItemStack s : OreDictionary.getOres(oreName)) {
                    if (s.getMetadata() == OreDictionary.WILDCARD_VALUE) {
                        net.minecraft.util.NonNullList<ItemStack> sub = net.minecraft.util.NonNullList.create();
                        s.getItem().getSubItems(net.minecraft.creativetab.CreativeTabs.SEARCH, sub);
                        out.addAll(sub);
                    } else {
                        out.add(s.copy());
                    }
                }
                return out;
            }
        }, count);
    }

    /** Fully custom matcher (used by the GroovyScript bridge). */
    public static ItemInput custom(Predicate<ItemStack> test, Supplier<List<ItemStack>> display, int count) {
        return new ItemInput(test, display, count);
    }

    public boolean matches(ItemStack s) { return test.test(s); }

    public int getCount() { return count; }

    /** Display alternatives, each with this input's count. */
    public List<ItemStack> getDisplayStacks() {
        List<ItemStack> out = new ArrayList<>();
        for (ItemStack s : display.get()) {
            ItemStack c = s.copy();
            c.setCount(count);
            out.add(c);
        }
        return out;
    }
}
