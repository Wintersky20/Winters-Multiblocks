package wsmb.config;

import java.util.ArrayList;
import java.util.List;

/** Validates a freshly parsed definition and fills layout defaults. */
public final class DefinitionValidator {
    private DefinitionValidator() {}

    /** @return list of human readable errors; empty when the definition is usable. */
    public static List<String> validate(MachineDefinition d) {
        List<String> errors = new ArrayList<>();
        if (d.id == null || !d.id.matches("[a-z0-9_]+")) {
            errors.add("'id' is required and must match [a-z0-9_]+ (got '" + d.id + "')");
        }
        if (d.structure == null) {
            errors.add("'structure' is missing");
        } else {
            errors.addAll(d.structure.compile());
        }
        MachineDefinition.MachineConfig m = d.machine;
        if (m == null) {
            errors.add("'machine' is missing");
            return errors;
        }
        if (m.itemInputs < 0 || m.itemOutputs < 0 || m.fluidInputs < 0 || m.fluidOutputs < 0) {
            errors.add("slot/tank counts must not be negative");
        }
        if (m.itemInputs > 27 || m.itemOutputs > 27 || m.fluidInputs > 8 || m.fluidOutputs > 8) {
            errors.add("too many slots/tanks (max 27 item, 8 fluid per side)");
        }
        if ((m.fluidInputs > 0 || m.fluidOutputs > 0) && m.tankCapacity <= 0) {
            errors.add("machine.tank_capacity must be > 0 when the machine has tanks");
        }
        if (m.defaultDuration < 1) errors.add("machine.default_duration must be >= 1");
        if (m.energyCapacity < 0 || m.energyMaxReceive < 0 || m.energyPerTick < 0) {
            errors.add("energy values must not be negative");
        }
        if (d.gui == null) d.gui = new MachineDefinition.GuiConfig();
        if (d.jei == null) d.jei = new MachineDefinition.JeiConfig();
        if (d.controller == null) d.controller = new MachineDefinition.ControllerConfig();
        if (d.power == null) d.power = new MachineDefinition.PowerConfig();
        if (d.upgrades == null) d.upgrades = new MachineDefinition.UpgradeConfig();
        try {
            d.powerMode = d.power.mode == null || d.power.mode.trim().isEmpty()
                    ? (m.energyCapacity > 0 ? PowerMode.ENERGY : PowerMode.NONE) : PowerMode.parse(d.power.mode);
        } catch (IllegalArgumentException e) {
            errors.add(e.getMessage());
            d.powerMode = PowerMode.NONE;
        }
        if (d.powerMode.usesEnergy() && m.energyCapacity <= 0) {
            errors.add("power.mode '" + d.power.mode + "' needs machine.energy_capacity > 0");
        }
        if (d.powerMode.usesFuel() && (d.power.fuelSlots < 1 || d.power.fuelSlots > 4)) {
            errors.add("power.fuel_slots must be between 1 and 4");
        }
        if (d.power.fuelConsumption <= 0) errors.add("power.fuel_consumption must be > 0");
        if (d.power.fuelBurnMultiplier <= 0) errors.add("power.fuel_burn_multiplier must be > 0");
        if (d.upgrades.slots < 0 || d.upgrades.slots > 6) errors.add("upgrades.slots must be between 0 and 6");
        if (d.upgrades.stackLimit < 1 || d.upgrades.stackLimit > 64) errors.add("upgrades.stack_limit must be between 1 and 64");
        if (d.render == null) d.render = new MachineDefinition.RenderConfig();
        if (d.render.enabled()) {
            if (d.render.offset == null || d.render.offset.length != 3) errors.add("render.offset must contain exactly 3 numbers");
            if (d.render.scale <= 0) errors.add("render.scale must be > 0");
        }
        if (!errors.isEmpty()) return errors;

        d.finalizeDefaults();
        checkSize(errors, "gui.item_inputs", d.gui.itemInputs == null ? 0 : d.gui.itemInputs.size(), m.itemInputs);
        checkSize(errors, "gui.item_outputs", d.gui.itemOutputs == null ? 0 : d.gui.itemOutputs.size(), m.itemOutputs);
        checkSize(errors, "gui.fuel_slots", d.gui.fuelSlots == null ? 0 : d.gui.fuelSlots.size(), d.powerMode.usesFuel() ? d.power.fuelSlots : 0);
        checkSize(errors, "gui.upgrade_slots", d.gui.upgradeSlots == null ? 0 : d.gui.upgradeSlots.size(), d.upgrades.slots);
        checkSize(errors, "gui.fluid_inputs", d.gui.fluidInputs == null ? 0 : d.gui.fluidInputs.size(), m.fluidInputs);
        checkSize(errors, "gui.fluid_outputs", d.gui.fluidOutputs == null ? 0 : d.gui.fluidOutputs.size(), m.fluidOutputs);
        return errors;
    }

    private static void checkSize(List<String> errors, String name, int have, int need) {
        if (have < need) {
            errors.add(name + " has " + have + " entries but the machine needs " + need);
        }
    }
}
