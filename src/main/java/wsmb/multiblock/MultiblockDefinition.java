package wsmb.multiblock;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * The "structure" object of a machine file.
 * <pre>
 * layers: bottom to top; each layer = rows from the BACK to the FRONT; each row = characters left to right
 *         as seen by a player standing in front of the controller. ' ' = ignored.
 * legend: one character -> block spec or an array of alternative specs.
 * orientation: "facing" (rotate with the controller, default) or "any" (try all four rotations).
 * </pre>
 */
public class MultiblockDefinition {
    public Map<String, JsonElement> legend = new LinkedHashMap<>();
    public List<List<String>> layers = new ArrayList<>();
    public String orientation = "facing";

    private transient List<Entry> entries = new ArrayList<>();
    private transient int cx, cy, cz, width, height, depth;

    /** One checked cell of the pattern. */
    public static final class Entry {
        public final int x, y, z;
        public final char symbol;
        public final List<BlockSpec> specs;

        Entry(int x, int y, int z, char symbol, List<BlockSpec> specs) {
            this.x = x; this.y = y; this.z = z; this.symbol = symbol; this.specs = specs;
        }

        public String describe() {
            StringBuilder sb = new StringBuilder();
            for (int i = 0; i < specs.size(); i++) {
                if (i > 0) sb.append(" or ");
                sb.append(specs.get(i).describe());
            }
            return sb.toString();
        }
    }

    public boolean isAnyOrientation() { return "any".equalsIgnoreCase(orientation); }
    public List<Entry> getEntries() { return Collections.unmodifiableList(entries); }
    public int getControllerX() { return cx; }
    public int getControllerY() { return cy; }
    public int getControllerZ() { return cz; }
    public int getWidth() { return width; }
    public int getHeight() { return height; }
    public int getDepth() { return depth; }

    /** Parses and checks the pattern. @return errors, empty when valid. */
    public List<String> compile() {
        List<String> errors = new ArrayList<>();
        entries = new ArrayList<>();
        if (layers == null || layers.isEmpty()) {
            errors.add("structure.layers is empty");
            return errors;
        }
        Map<Character, List<BlockSpec>> specs = new HashMap<>();
        if (legend != null) {
            for (Map.Entry<String, JsonElement> e : legend.entrySet()) {
                if (e.getKey().length() != 1) {
                    errors.add("legend key '" + e.getKey() + "' must be exactly one character");
                    continue;
                }
                try {
                    specs.put(e.getKey().charAt(0), parseSpecs(e.getValue()));
                } catch (IllegalArgumentException ex) {
                    errors.add("legend '" + e.getKey() + "': " + ex.getMessage());
                }
            }
        }
        height = layers.size();
        depth = -1;
        width = -1;
        int controllers = 0;
        Set<Character> reported = new HashSet<>();
        for (int y = 0; y < layers.size(); y++) {
            List<String> rows = layers.get(y);
            if (rows == null || rows.isEmpty()) {
                errors.add("layer " + y + " has no rows");
                continue;
            }
            if (depth < 0) depth = rows.size();
            else if (rows.size() != depth) errors.add("layer " + y + " has " + rows.size() + " rows, expected " + depth);
            for (int z = 0; z < rows.size(); z++) {
                String row = rows.get(z);
                if (width < 0) width = row.length();
                else if (row.length() != width) errors.add("layer " + y + " row " + z + " has length " + row.length() + ", expected " + width);
                for (int x = 0; x < row.length(); x++) {
                    char ch = row.charAt(x);
                    if (ch == ' ') continue;
                    List<BlockSpec> list = specs.get(ch);
                    if (list == null) {
                        if (reported.add(ch)) errors.add("symbol '" + ch + "' is used in the layers but missing from the legend");
                        continue;
                    }
                    if (list.size() == 1 && list.get(0).getKind() == BlockSpec.Kind.CONTROLLER) {
                        controllers++;
                        cx = x; cy = y; cz = z;
                        continue;
                    }
                    boolean any = false;
                    for (BlockSpec s : list) {
                        if (s.getKind() == BlockSpec.Kind.CONTROLLER) {
                            if (reported.add('\0')) errors.add("'controller' cannot be mixed with alternatives");
                        }
                        if (s.getKind() == BlockSpec.Kind.ANY) any = true;
                    }
                    if (!any) entries.add(new Entry(x, y, z, ch, list));
                }
            }
        }
        if (controllers != 1) errors.add("the pattern must contain exactly one controller symbol (found " + controllers + ")");
        return errors;
    }

    private static List<BlockSpec> parseSpecs(JsonElement el) {
        List<BlockSpec> out = new ArrayList<>();
        if (el == null || el.isJsonNull()) throw new IllegalArgumentException("value is null");
        if (el.isJsonPrimitive()) {
            out.add(BlockSpec.parse(el.getAsString()));
        } else if (el.isJsonArray()) {
            JsonArray arr = el.getAsJsonArray();
            if (arr.size() == 0) throw new IllegalArgumentException("empty alternative list");
            for (JsonElement e : arr) {
                if (!e.isJsonPrimitive()) throw new IllegalArgumentException("alternatives must be strings");
                out.add(BlockSpec.parse(e.getAsString()));
            }
        } else {
            throw new IllegalArgumentException("must be a string or an array of strings");
        }
        return out;
    }

    /** Resolves registry names after all mods registered their blocks. @return unknown block names. */
    public List<String> resolveBlocks() {
        List<String> missing = new ArrayList<>();
        for (Entry e : entries) {
            for (BlockSpec s : e.specs) {
                if (!s.resolve()) missing.add(s.getBlockName().toString());
            }
        }
        return missing;
    }
}
