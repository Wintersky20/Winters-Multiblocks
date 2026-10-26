package wsmb.multiblock;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import net.minecraft.block.Block;
import net.minecraft.block.properties.IProperty;
import net.minecraft.block.state.IBlockState;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

/**
 * One accepted block in a structure legend. Syntax:
 * "modid:block", "modid:block[prop=value,prop2=value]", "*" (anything), "air", "controller".
 */
public final class BlockSpec {
    public enum Kind { ANY, AIR, CONTROLLER, BLOCK }

    private final Kind kind;
    private final String raw;
    private final ResourceLocation name;
    private final Map<String, String> props;
    private Block block;

    private BlockSpec(Kind kind, String raw, ResourceLocation name, Map<String, String> props) {
        this.kind = kind;
        this.raw = raw;
        this.name = name;
        this.props = props;
    }

    public static BlockSpec parse(String text) {
        String s = text == null ? "" : text.trim();
        if (s.isEmpty()) throw new IllegalArgumentException("empty block name");
        if (s.equals("*") || s.equalsIgnoreCase("any")) return new BlockSpec(Kind.ANY, s, null, Collections.<String, String>emptyMap());
        if (s.equalsIgnoreCase("air") || s.equals("minecraft:air")) return new BlockSpec(Kind.AIR, s, null, Collections.<String, String>emptyMap());
        if (s.equalsIgnoreCase("controller")) return new BlockSpec(Kind.CONTROLLER, s, null, Collections.<String, String>emptyMap());
        String n = s;
        Map<String, String> props = new LinkedHashMap<>();
        int b = s.indexOf('[');
        if (b >= 0) {
            if (!s.endsWith("]")) throw new IllegalArgumentException("missing ']' in '" + s + "'");
            n = s.substring(0, b);
            for (String part : s.substring(b + 1, s.length() - 1).split(",")) {
                if (part.trim().isEmpty()) continue;
                String[] kv = part.split("=", 2);
                if (kv.length != 2) throw new IllegalArgumentException("bad property '" + part + "' in '" + s + "'");
                props.put(kv[0].trim(), kv[1].trim());
            }
        }
        n = n.trim();
        if (!n.contains(":")) n = "minecraft:" + n;
        return new BlockSpec(Kind.BLOCK, s, new ResourceLocation(n), props);
    }

    public Kind getKind() { return kind; }

    public String describe() { return raw; }

    /** Looks the block up in the registry. Safe to call repeatedly; false while the block is unknown. */
    public boolean resolve() {
        if (kind != Kind.BLOCK) return true;
        if (block != null) return true;
        if (Block.REGISTRY.containsKey(name)) block = Block.REGISTRY.getObject(name);
        return block != null;
    }

    public ResourceLocation getBlockName() { return name; }

    public boolean matches(World world, BlockPos pos, IBlockState state, Block controllerBlock) {
        switch (kind) {
            case ANY: return true;
            case AIR: return state.getBlock().isAir(state, world, pos);
            case CONTROLLER: return state.getBlock() == controllerBlock;
            default: break;
        }
        if (!resolve() || state.getBlock() != block) return false;
        for (Map.Entry<String, String> e : props.entrySet()) {
            IProperty<?> prop = block.getBlockState().getProperty(e.getKey());
            if (prop == null || !propEquals(state, prop, e.getValue())) return false;
        }
        return true;
    }

    private static <T extends Comparable<T>> boolean propEquals(IBlockState state, IProperty<T> prop, String value) {
        return prop.getName(state.getValue(prop)).equals(value);
    }
}
