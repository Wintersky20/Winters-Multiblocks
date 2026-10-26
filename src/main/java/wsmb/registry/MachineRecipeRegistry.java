package wsmb.registry;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CopyOnWriteArrayList;
import javax.annotation.Nullable;
import wsmb.WSMB;
import wsmb.api.IMachineRecipe;
import wsmb.api.IWSMBMachine;

/**
 * All recipes of all machines. Script changes are tracked separately so a script reload can undo them.
 */
public final class MachineRecipeRegistry {
    private static final Map<String, Map<String, IMachineRecipe>> RECIPES = new HashMap<>();
    private static final Map<String, List<IMachineRecipe>> SCRIPT_ADDED = new HashMap<>();
    private static final Map<String, List<IMachineRecipe>> SCRIPT_REMOVED = new HashMap<>();
    private static final List<Runnable> LISTENERS = new CopyOnWriteArrayList<>();

    private MachineRecipeRegistry() {}

    public static void addListener(Runnable r) { LISTENERS.add(r); }

    private static void changed() {
        for (Runnable r : LISTENERS) {
            try { r.run(); } catch (Throwable t) { WSMB.LOGGER.warn("[wsmb] recipe listener failed: {}", t.toString()); }
        }
    }

    private static synchronized Map<String, IMachineRecipe> map(String machineId) {
        Map<String, IMachineRecipe> m = RECIPES.get(machineId);
        if (m == null) {
            m = new LinkedHashMap<>();
            RECIPES.put(machineId, m);
        }
        return m;
    }

    public static boolean register(IMachineRecipe r) { return put(r, false); }

    /** Adds a recipe that is undone by {@link #restoreScripted(String)}. */
    public static boolean addScripted(IMachineRecipe r) { return put(r, true); }

    private static boolean put(IMachineRecipe r, boolean scripted) {
        Map<String, IMachineRecipe> m = map(r.getMachineId());
        synchronized (m) {
            if (m.containsKey(r.getId())) {
                WSMB.LOGGER.warn("[wsmb] Recipe id '{}' already exists for machine '{}', skipped.", r.getId(), r.getMachineId());
                return false;
            }
            m.put(r.getId(), r);
        }
        if (scripted) {
            synchronized (RecipeLists.class) {
                List<IMachineRecipe> l = SCRIPT_ADDED.get(r.getMachineId());
                if (l == null) { l = new ArrayList<>(); SCRIPT_ADDED.put(r.getMachineId(), l); }
                l.add(r);
            }
        }
        changed();
        return true;
    }

    /** Permanent removal (not undone on reload). */
    public static boolean remove(String machineId, String id) {
        Map<String, IMachineRecipe> m = map(machineId);
        boolean removed;
        synchronized (m) { removed = m.remove(id) != null; }
        if (removed) changed();
        return removed;
    }

    /** Removal done by a script; restored on reload. */
    public static boolean removeScripted(String machineId, String id) {
        Map<String, IMachineRecipe> m = map(machineId);
        IMachineRecipe r;
        synchronized (m) { r = m.remove(id); }
        if (r == null) return false;
        synchronized (RecipeLists.class) {
            List<IMachineRecipe> added = SCRIPT_ADDED.get(machineId);
            if (added == null || !added.remove(r)) {
                List<IMachineRecipe> l = SCRIPT_REMOVED.get(machineId);
                if (l == null) { l = new ArrayList<>(); SCRIPT_REMOVED.put(machineId, l); }
                l.add(r);
            }
        }
        changed();
        return true;
    }

    /** Undo every scripted add/remove of one machine (script reload). */
    public static void restoreScripted(String machineId) {
        Map<String, IMachineRecipe> m = map(machineId);
        List<IMachineRecipe> added, removed;
        synchronized (RecipeLists.class) {
            added = SCRIPT_ADDED.remove(machineId);
            removed = SCRIPT_REMOVED.remove(machineId);
        }
        synchronized (m) {
            if (added != null) for (IMachineRecipe r : added) m.remove(r.getId());
            if (removed != null) for (IMachineRecipe r : removed) m.put(r.getId(), r);
        }
        changed();
    }

    @Nullable
    public static IMachineRecipe get(String machineId, String id) {
        Map<String, IMachineRecipe> m = map(machineId);
        synchronized (m) { return m.get(id); }
    }

    public static Collection<IMachineRecipe> getRecipes(String machineId) {
        Map<String, IMachineRecipe> m = map(machineId);
        synchronized (m) {
            return m.isEmpty() ? Collections.<IMachineRecipe>emptyList() : new ArrayList<>(m.values());
        }
    }

    @Nullable
    public static IMachineRecipe findRecipe(IWSMBMachine machine) {
        Map<String, IMachineRecipe> m = map(machine.getDefinition().id);
        synchronized (m) {
            for (IMachineRecipe r : m.values()) {
                if (r.matches(machine)) return r;
            }
        }
        return null;
    }

    private static final class RecipeLists {}
}
