package wsmb.integration.jei;

import wsmb.config.MachineDefinition;

/**
 * The only class the GUI talks to for JEI. It is only ever called after checking that JEI is loaded,
 * so JEI classes are never touched without JEI.
 */
public final class JeiBridge {
    private JeiBridge() {}

    public static void showRecipes(MachineDefinition def) {
        WSMBJeiPlugin.showCategory(WSMBJeiPlugin.uid(def));
    }
}
