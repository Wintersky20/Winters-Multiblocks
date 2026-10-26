package wsmb.config;

import com.google.gson.JsonArray;
import java.util.ArrayList;
import java.util.List;
import wsmb.machine.FuelEntry;
import wsmb.machine.UpgradeEntry;
import wsmb.multiblock.MultiblockDefinition;

/**
 * One JSON machine file. Gson fills this using lower_case_with_underscores names
 * (e.g. Java {@code itemInputs} is JSON {@code item_inputs}).
 */
public class MachineDefinition {
    public String id;
    public String displayName;
    public boolean enabled = true;
    /** Behavior id, see BehaviorRegistry. Default "wsmb:processing". */
    public String type = "wsmb:processing";
    public ControllerConfig controller = new ControllerConfig();
    public MultiblockDefinition structure;
    public MachineConfig machine = new MachineConfig();
    public PowerConfig power = new PowerConfig();
    public UpgradeConfig upgrades = new UpgradeConfig();
    public GuiConfig gui = new GuiConfig();
    public JeiConfig jei = new JeiConfig();
    public RenderConfig render = new RenderConfig();
    /** Optional built-in recipes (parsed in postInit once all items exist). */
    public JsonArray recipes;

    // ---- filled by the validator / postInit, never read from JSON
    public transient PowerMode powerMode = PowerMode.NONE;
    public transient List<FuelEntry> fuelEntries = new ArrayList<>();
    public transient List<UpgradeEntry> upgradeEntries = new ArrayList<>();

    public static class ControllerConfig {
        /** Path of the controller block registry name (namespace is always wsmb). Default: &lt;id&gt;_controller. */
        public String registryName;
        public float hardness = 3.5f;
        public float resistance = 15.0f;
        public int lightLevel = 0;
    }

    public static class MachineConfig {
        public int itemInputs = 1;
        public int itemOutputs = 1;
        public int fluidInputs = 0;
        public int fluidOutputs = 0;
        public int tankCapacity = 8000;
        /** FE buffer size. Used when power.mode is energy or both. */
        public int energyCapacity = 0;
        public int energyMaxReceive = 0;
        /** Default FE/t for recipes that do not specify their own. */
        public int energyPerTick = 0;
        public int defaultDuration = 100;
        /** Ticks between structure checks, 0 = use global config. */
        public int checkInterval = 0;
    }

    /** Power source selection and solid-fuel settings. */
    public static class PowerConfig {
        /** "none" | "energy" | "fuel" | "both". Default: energy when machine.energy_capacity &gt; 0, otherwise none. */
        public String mode;
        /** Number of fuel slots (1-4) when the mode uses fuel. */
        public int fuelSlots = 1;
        /** Burn ticks used per processing tick (1.0 = a 1600 tick coal powers 1600 ticks of work). */
        public float fuelConsumption = 1.0f;
        /** Multiplies every burn time (vanilla and custom). */
        public float fuelBurnMultiplier = 1.0f;
        /** Accept everything vanilla/other mods let you burn in a furnace (coal, charcoal, logs, planks...). */
        public boolean useVanillaFuels = true;
        /** Extra / overriding fuels: [{"item":"minecraft:blaze_rod","burn_time":2400}, {"ore":"logWood","burn_time":300}] */
        public JsonArray fuels;
    }

    /** Upgrade slots, shown under the progress bar. They are NOT reachable by hoppers, pipes or ports. */
    public static class UpgradeConfig {
        public int slots = 0;
        /** Max items per upgrade slot. Effects are applied once per item in the stack. */
        public int stackLimit = 1;
        /** [{"item":"minecraft:flint","output":1.5}, {"item":"modid:augment","meta":3,"speed":1.5,"energy":1.25}] */
        public JsonArray items;
    }

    public static class Slot {
        public int x;
        public int y;
        public Slot() {}
        public Slot(int x, int y) { this.x = x; this.y = y; }
    }

    public static class Rect {
        public int x;
        public int y;
        public int w = 16;
        public int h = 18;
        /** Optional u/v of the "filled" sprite inside gui.texture (progress and energy bars). -1 = draw procedurally. */
        public int u = -1;
        public int v = -1;
        public Rect() {}
        public Rect(int x, int y, int w, int h) { this.x = x; this.y = y; this.w = w; this.h = h; }
    }

    public static class GuiConfig {
        /** Optional texture (e.g. "wsmb:textures/gui/crusher.png", 256x256). When absent a panel is drawn procedurally. */
        public String texture;
        public int width = 0;
        public int height = 0;
        public List<Slot> itemInputs;
        public List<Slot> itemOutputs;
        public List<Slot> fuelSlots;
        public List<Slot> upgradeSlots;
        public List<Rect> fluidInputs;
        public List<Rect> fluidOutputs;
        /** Clicking this area opens the recipes of the machine in JEI (always on, nothing to configure). */
        public Rect progressBar;
        public Rect energyBar;
        public Rect burnBar;
        public Slot status;
        public int playerInventoryX = 8;
        public int playerInventoryY = -1;
    }

    /**
     * Optional 3D model drawn over the whole structure while formed (OBJ or vanilla JSON block model).
     * Model space: 1 unit = 1 block, origin = minimum corner of the controller block, machine front = SOUTH (+Z),
     * +X = right when looking at the front.
     */
    public static class RenderConfig {
        /** e.g. "wsmb:machine/crusher.obj" (assets/wsmb/models/machine/crusher.obj) or "wsmb:block/my_json_model". */
        public String model;
        /** Replace the real structure blocks with invisible proxies while formed (restored when broken/unformed). */
        public boolean hideStructure = true;
        public float[] offset = {0f, 0f, 0f};
        public float scale = 1.0f;
        /** OBJ only: flip the V texture coordinate (true for Blender exports). */
        public boolean flipV = true;
        /** Set by the client when the model could not be loaded; the normal block is shown instead. */
        public transient boolean failed;

        public boolean enabled() { return model != null && !model.trim().isEmpty(); }
    }

    public static class JeiConfig {
        public boolean enabled = true;
        public String title;
    }

    public String controllerName() {
        String n = controller.registryName;
        if (n == null || n.trim().isEmpty()) {
            return id + "_controller";
        }
        int i = n.indexOf(':');
        return i >= 0 ? n.substring(i + 1) : n;
    }

    /**
     * Fills every unspecified GUI position with an auto layout. Call after counts and power mode are validated.
     * Layout: left column = energy bar, then the fuel slot(s) with their burn bar; middle = inputs, progress arrow with
     * the UPGRADE slots right under it, outputs, tanks.
     */
    public void finalizeDefaults() {
        if (displayName == null || displayName.trim().isEmpty()) displayName = id;
        if (type == null || type.trim().isEmpty()) type = "wsmb:processing";
        if (powerMode.usesEnergy() && machine.energyMaxReceive <= 0) {
            machine.energyMaxReceive = Math.max(1, machine.energyCapacity / 10);
        }
        final int ni = machine.itemInputs, no = machine.itemOutputs, fi = machine.fluidInputs, fo = machine.fluidOutputs;
        final boolean energy = powerMode.usesEnergy();
        final int nf = powerMode.usesFuel() ? power.fuelSlots : 0;
        final int nu = Math.max(0, upgrades.slots);
        final int inCols = Math.max(1, Math.min(ni, 3));
        final int outCols = Math.max(1, Math.min(no, 2));
        final int inRows = (ni + inCols - 1) / inCols;
        final int outRows = (no + outCols - 1) / outCols;
        final int upCols = Math.max(1, Math.min(nu, 3));
        final int upRows = (nu + upCols - 1) / upCols;

        // height of the central item/tank area, then what the left column and the upgrade rows under the arrow need
        int areaItems = Math.max(Math.max(inRows, outRows) * 18, (fi > 0 || fo > 0) ? 50 : 0);
        if (areaItems < 18) areaItems = 18;
        final int arrowRel = (areaItems - 17) / 2;
        final boolean leftCol = energy || nf > 0;
        final int leftH = (energy ? 55 : 0) + nf * 18 + (nf > 0 ? 4 : 0);
        final int upgradeH = nu > 0 ? arrowRel + 25 + upRows * 18 : 0;
        final int areaH = Math.max(areaItems, Math.max(leftH, upgradeH));

        // the column holding the arrow is wider when there are several upgrade slots
        final int arrowCol = Math.max(30, nu > 0 ? upCols * 18 + 6 : 0);
        int contentW = (leftCol ? 22 : 0) + (fi > 0 ? fi * 20 + 4 : 0) + (ni > 0 ? inCols * 18 + 6 : 0) + arrowCol
                + (no > 0 ? outCols * 18 + 6 : 0) + (fo > 0 ? fo * 20 : 0);
        if (gui.width <= 0) gui.width = Math.max(176, contentW + 16);
        int cx = Math.max(8, (gui.width - contentW) / 2);

        // left column: energy bar, then the fuel slot(s) and their burn bar
        if (energy && gui.energyBar == null) gui.energyBar = new Rect(cx + 4, 18, 10, 50);
        if (gui.fuelSlots == null) {
            gui.fuelSlots = new ArrayList<>();
            int y0 = 18 + (energy ? 55 : 0);
            for (int i = 0; i < nf; i++) gui.fuelSlots.add(new Slot(cx + 1, y0 + i * 18));
        }
        if (gui.burnBar == null && nf > 0 && !gui.fuelSlots.isEmpty()) {
            Slot f0 = gui.fuelSlots.get(0);
            gui.burnBar = new Rect(f0.x, f0.y + nf * 18, 16, 3);
        }
        if (leftCol) cx += 22;

        if (gui.fluidInputs == null) {
            gui.fluidInputs = new ArrayList<>();
            for (int i = 0; i < fi; i++) gui.fluidInputs.add(new Rect(cx + i * 20, 18, 16, 50));
        }
        if (fi > 0) cx += fi * 20 + 4;
        if (gui.itemInputs == null) {
            gui.itemInputs = new ArrayList<>();
            int y0 = 18 + (areaItems - inRows * 18) / 2;
            for (int i = 0; i < ni; i++) gui.itemInputs.add(new Slot(cx + (i % inCols) * 18, y0 + (i / inCols) * 18));
        }
        if (ni > 0) cx += inCols * 18 + 6;

        // progress arrow, with the upgrade slots directly UNDER it (centred on the arrow)
        if (gui.progressBar == null) gui.progressBar = new Rect(cx + (arrowCol - 30) / 2, 18 + arrowRel, 24, 17);
        if (gui.upgradeSlots == null) {
            gui.upgradeSlots = new ArrayList<>();
            int center = gui.progressBar.x + gui.progressBar.w / 2;
            for (int i = 0; i < nu; i++) {
                int inRow = Math.min(upCols, nu - (i / upCols) * upCols);
                int frameLeft = center - inRow * 18 / 2;
                gui.upgradeSlots.add(new Slot(frameLeft + (i % upCols) * 18 + 1, gui.progressBar.y + 25 + (i / upCols) * 18));
            }
        }
        cx += arrowCol;

        if (gui.itemOutputs == null) {
            gui.itemOutputs = new ArrayList<>();
            int y0 = 18 + (areaItems - outRows * 18) / 2;
            for (int i = 0; i < no; i++) gui.itemOutputs.add(new Slot(cx + (i % outCols) * 18, y0 + (i / outCols) * 18));
        }
        if (no > 0) cx += outCols * 18 + 6;
        if (gui.fluidOutputs == null) {
            gui.fluidOutputs = new ArrayList<>();
            for (int i = 0; i < fo; i++) gui.fluidOutputs.add(new Rect(cx + i * 20, 18, 16, 50));
        }
        if (gui.playerInventoryY < 0) gui.playerInventoryY = Math.max(84, 18 + areaH + 14);
        if (gui.height <= 0) gui.height = gui.playerInventoryY + 82;
        if (gui.status == null) gui.status = new Slot(gui.width - 14, 7);
        if (gui.texture != null && gui.texture.trim().isEmpty()) gui.texture = null;
    }
}
