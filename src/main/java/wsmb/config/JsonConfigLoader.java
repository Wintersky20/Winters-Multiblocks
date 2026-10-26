package wsmb.config;

import com.google.gson.FieldNamingPolicy;
import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import java.io.File;
import java.io.FileInputStream;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.Arrays;
import wsmb.WSMB;
import wsmb.registry.MachineRegistry;

/** Loads every *.json machine definition from config/wsmb/wsmb_multiblocks/. Never throws. */
public final class JsonConfigLoader {
    private static final Gson GSON = new GsonBuilder()
            .setFieldNamingPolicy(FieldNamingPolicy.LOWER_CASE_WITH_UNDERSCORES)
            .setLenient()
            .create();

    public static final String[] EXAMPLES = {"crusher", "furnace", "metal_press", "chemical_mixer", "assembler"};

    private JsonConfigLoader() {}

    public static void loadAll(File dir) {
        String[] existing = dir.exists() ? dir.list() : null;
        if (!dir.exists()) dir.mkdirs();
        if (WSMBConfig.generateExamples && (existing == null || existing.length == 0)) {
            writeExamples(dir);
        }
        File[] files = dir.listFiles((d, name) -> name.toLowerCase().endsWith(".json"));
        if (files == null) {
            WSMB.LOGGER.error("[wsmb] Cannot list machine definitions in {}", dir);
            return;
        }
        Arrays.sort(files);
        int loaded = 0;
        for (File f : files) {
            try (Reader r = new InputStreamReader(new FileInputStream(f), StandardCharsets.UTF_8)) {
                MachineDefinition def = GSON.fromJson(r, MachineDefinition.class);
                if (def == null) {
                    WSMB.LOGGER.error("[wsmb] {} is empty, skipping", f.getName());
                    continue;
                }
                if (!def.enabled) {
                    WSMB.LOGGER.info("[wsmb] {} ('{}') is disabled, skipping", f.getName(), def.id);
                    continue;
                }
                if (MachineRegistry.register(def, f.getName())) loaded++;
            } catch (Exception e) {
                WSMB.LOGGER.error("[wsmb] Failed to parse {}: {}", f.getName(), e.toString());
            }
        }
        WSMB.LOGGER.info("[wsmb] Loaded {} machine definition(s) from {}", loaded, dir);
    }

    /** Rewrites the documented all-options reference next to wsmb.cfg on every start so it always matches this version. */
    public static void writeReference(File configDir) {
        try (InputStream in = WSMB.class.getResourceAsStream("/assets/wsmb/examples/_all_options.jsonc")) {
            if (in == null) return;
            Files.copy(in, new File(configDir, "wsmb_all_options_example.jsonc").toPath(), java.nio.file.StandardCopyOption.REPLACE_EXISTING);
        } catch (Exception e) {
            WSMB.LOGGER.warn("[wsmb] Could not write wsmb_all_options_example.jsonc: {}", e.toString());
        }
    }

    private static void writeExamples(File dir) {
        for (String name : EXAMPLES) {
            try (InputStream in = WSMB.class.getResourceAsStream("/assets/wsmb/examples/" + name + ".json")) {
                if (in == null) continue;
                Files.copy(in, new File(dir, name + ".json").toPath());
            } catch (Exception e) {
                WSMB.LOGGER.warn("[wsmb] Could not write example {}.json: {}", name, e.toString());
            }
        }
        WSMB.LOGGER.info("[wsmb] Wrote example machine definitions to {}", dir);
    }
}
