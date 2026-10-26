package wsmb.machine;

import wsmb.api.IMachineBehavior;
import wsmb.api.IMachineRecipe;
import wsmb.config.MachineDefinition;
import wsmb.registry.MachineRecipeRegistry;

/**
 * Server side processing. Inputs are only consumed when a recipe completes, and only when its outputs fit,
 * so nothing is lost when a machine stalls, unforms, or a recipe is removed while running.
 * Power: FE per tick, solid fuel burn ticks, or either (see PowerMode); upgrades scale speed, power use and output.
 */
public final class MachineProcessor {
    private MachineProcessor() {}

    public static void tick(TileEntityMachine te) {
        MachineDefinition def = te.getDefinition();
        IMachineBehavior behavior = te.getBehavior();
        behavior.onTick(te);

        IMachineRecipe recipe = null;
        if (!te.getCurrentRecipeId().isEmpty()) {
            IMachineRecipe cur = MachineRecipeRegistry.get(def.id, te.getCurrentRecipeId());
            if (cur != null && cur.matches(te)) recipe = cur;
        }
        if (recipe == null) recipe = behavior.findRecipe(te);

        if (recipe == null) {
            te.resetProgress();
            te.setStatus(MachineStatus.NO_RECIPE);
            return;
        }
        if (!recipe.getId().equals(te.getCurrentRecipeId())) {
            te.setCurrentRecipeId(recipe.getId());
            te.setProgress(0);
        }
        te.setMaxProgress(Math.max(1, recipe.getDuration()));

        if (!recipe.canOutput(te)) {
            te.setStatus(MachineStatus.OUTPUT_FULL);
            return;
        }
        if (!behavior.canProcess(te, recipe)) {
            te.setStatus(MachineStatus.IDLE);
            return;
        }

        UpgradeStats up = te.getUpgradeStats();
        int base = recipe.getEnergyPerTick() >= 0 ? recipe.getEnergyPerTick() : def.machine.energyPerTick;
        int cost = base > 0 ? Math.max(1, (int) Math.ceil(base * up.energy)) : 0;
        boolean spendEnergy = false;
        boolean spendFuel = false;
        switch (def.powerMode) {
            case ENERGY:
                if (cost > 0) {
                    if (te.getEnergyStorage().getEnergyStored() < cost) {
                        te.setStatus(MachineStatus.NO_ENERGY);
                        return;
                    }
                    spendEnergy = true;
                }
                break;
            case FUEL:
                if (!te.ensureBurning()) {
                    te.setStatus(MachineStatus.NO_FUEL);
                    return;
                }
                spendFuel = true;
                break;
            case BOTH:
                if (cost > 0 && te.getEnergyStorage().getEnergyStored() >= cost) {
                    spendEnergy = true;
                } else if (te.ensureBurning()) {
                    spendFuel = true;
                } else {
                    te.setStatus(MachineStatus.NO_POWER);
                    return;
                }
                break;
            default:
                break;
        }
        if (spendEnergy) te.getEnergyStorage().consume(cost);
        if (spendFuel) te.burn(def.power.fuelConsumption * up.energy);

        te.addProgress(up.speed);
        te.setStatus(MachineStatus.RUNNING);
        if (te.getProgress() >= te.getMaxProgress()) {
            recipe.consumeInputs(te);
            recipe.produceOutputs(te);
            behavior.onRecipeComplete(te, recipe);
            te.resetProgress();
        }
        te.markDirty();
    }
}
