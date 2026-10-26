package wsmb.config;

import java.io.File;
import net.minecraftforge.common.config.Configuration;

/** Global settings stored in config/wsmb/wsmb.cfg. */
public final class WSMBConfig {
    public static boolean debug = false;
    public static boolean generateExamples = true;
    public static boolean registerCraftingRecipes = true;
    public static boolean structureMessages = true;
    public static boolean openGuiFromStructure = true;
    public static int structureCheckInterval = 20;
    public static File configDir;

    private WSMBConfig() {}

    public static void load(File minecraftConfigDir) {
        configDir = new File(minecraftConfigDir, "wsmb");
        configDir.mkdirs();
        Configuration cfg = new Configuration(new File(configDir, "wsmb.cfg"));
        try {
            cfg.load();
            debug = cfg.getBoolean("debug", "general", false, "Verbose logging of structure checks and recipe registration.");
            generateExamples = cfg.getBoolean("generateExamples", "general", true,
                    "Write example machine definitions to wsmb_multiblocks/ when the folder is missing or empty.");
            registerCraftingRecipes = cfg.getBoolean("registerCraftingRecipes", "general", true,
                    "Register default crafting recipes for casings, ports and machine controllers.");
            structureMessages = cfg.getBoolean("structureMessages", "general", true,
                    "Tell players why a structure failed to form when they right-click the controller.");
            openGuiFromStructure = cfg.getBoolean("openGuiFromStructure", "general", true,
                    "Right-clicking any block of a formed structure opens the machine GUI (sneak with an item in hand to bypass).");
            structureCheckInterval = cfg.getInt("structureCheckInterval", "general", 20, 1, 1200,
                    "Ticks between structure re-validation of a controller (a machine can override this).");
        } finally {
            if (cfg.hasChanged()) {
                cfg.save();
            }
        }
    }
}
