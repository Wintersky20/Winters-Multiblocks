package wsmb.registry;

import java.io.File;
import java.util.Collection;
import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import javax.annotation.Nullable;
import net.minecraftforge.fml.common.Loader;
import wsmb.WSMB;
import wsmb.config.DefinitionValidator;
import wsmb.config.JsonConfigLoader;
import wsmb.config.MachineDefinition;
import wsmb.config.WSMBConfig;

public final class MachineRegistry {
    private static final Map<String, MachineDefinition> MACHINES = new LinkedHashMap<>();
    private static final Set<String> CONTROLLER_NAMES = new HashSet<>();
    private static boolean loaded;

    private MachineRegistry() {}

    /** Idempotent. Loads config + JSON definitions the first time it is called. */
    public static synchronized void ensureLoaded() {
        if (loaded) return;
        loaded = true;
        File cfgDir = Loader.instance().getConfigDir();
        if (cfgDir == null) cfgDir = new File("config");
        WSMBConfig.load(cfgDir);
        JsonConfigLoader.writeReference(WSMBConfig.configDir);
        JsonConfigLoader.loadAll(new File(WSMBConfig.configDir, "wsmb_multiblocks"));
    }

    /** Validates and registers. Logs and returns false on any problem (never throws). */
    public static synchronized boolean register(MachineDefinition def, String source) {
        List<String> errors = DefinitionValidator.validate(def);
        if (!errors.isEmpty()) {
            for (String e : errors) WSMB.LOGGER.error("[wsmb] {} ({}): {}", source, def.id, e);
            WSMB.LOGGER.error("[wsmb] Machine from {} was NOT registered.", source);
            return false;
        }
        if (MACHINES.containsKey(def.id)) {
            WSMB.LOGGER.error("[wsmb] Duplicate machine id '{}' in {} - ignoring this definition.", def.id, source);
            return false;
        }
        if (!CONTROLLER_NAMES.add(def.controllerName())) {
            WSMB.LOGGER.error("[wsmb] Controller block name '{}' of machine '{}' ({}) is already used - ignoring.",
                    def.controllerName(), def.id, source);
            return false;
        }
        MACHINES.put(def.id, def);
        if (WSMBConfig.debug) WSMB.LOGGER.info("[wsmb] Registered machine '{}' from {}", def.id, source);
        return true;
    }

    @Nullable
    public static synchronized MachineDefinition get(String id) { return MACHINES.get(id); }

    public static synchronized Collection<MachineDefinition> all() {
        return Collections.unmodifiableList(new java.util.ArrayList<>(MACHINES.values()));
    }

    /** postInit: now every mod registered its blocks, so legend entries can be resolved. */
    public static synchronized void resolveAll() {
        for (MachineDefinition d : MACHINES.values()) {
            for (String missing : d.structure.resolveBlocks()) {
                WSMB.LOGGER.error("[wsmb] Machine '{}': unknown block '{}' in structure - it can never form until fixed.", d.id, missing);
            }
            wsmb.machine.FuelRegistry.resolve(d);
            wsmb.machine.UpgradeRegistry.resolve(d);
            if (!BehaviorRegistry.has(d.type)) {
                WSMB.LOGGER.warn("[wsmb] Machine '{}': unknown behavior '{}', using {}", d.id, d.type, BehaviorRegistry.DEFAULT);
            }
        }
    }
}
