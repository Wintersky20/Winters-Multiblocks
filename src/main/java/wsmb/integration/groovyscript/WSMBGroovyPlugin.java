package wsmb.integration.groovyscript;

import com.cleanroommc.groovyscript.api.GroovyPlugin;
import com.cleanroommc.groovyscript.compat.mods.GroovyContainer;
import java.lang.reflect.Method;
import javax.annotation.Nonnull;
import wsmb.WSMB;
import wsmb.config.MachineDefinition;
import wsmb.registry.MachineRegistry;

/**
 * Exposes every JSON machine to scripts as mods.wsmb.&lt;machine_id&gt;.
 * GroovyScript finds this class by itself (it implements GroovyPlugin) and instantiates it.
 */
public class WSMBGroovyPlugin implements GroovyPlugin {
    @Nonnull
    @Override
    public String getModId() { return WSMB.MODID; }

    @Nonnull
    @Override
    public String getContainerName() { return WSMB.NAME; }

    @Override
    public void onCompatLoaded(GroovyContainer<?> container) {
        // GroovyScript can load its compat BEFORE this mod's own preInit has read the machine JSON files.
        // ensureLoaded() is idempotent, so the machines are always known here.
        MachineRegistry.ensureLoaded();
        int count = 0;
        for (MachineDefinition d : MachineRegistry.all()) {
            if (addRegistry(container, new MachineGsRegistry(d.id))) count++;
        }
        WSMB.LOGGER.info("[wsmb] GroovyScript: {} machine(s) available as mods.{}.<machine_id>", count, WSMB.MODID);
    }

    /**
     * GroovyScript renamed the registrar accessor between releases
     * (getVirtualizedRegistrar() in 0.7.x, getRegistrar() in current versions), so it is looked up by name.
     * With a current GroovyScript this is equivalent to: container.getRegistrar().addRegistry(registry);
     */
    private static boolean addRegistry(GroovyContainer<?> container, Object registry) {
        for (String accessor : new String[] {"getRegistrar", "getVirtualizedRegistrar"}) {
            Object registrar;
            try {
                registrar = GroovyContainer.class.getMethod(accessor).invoke(container);
            } catch (NoSuchMethodException e) {
                continue; // try the next known name
            } catch (Exception e) {
                WSMB.LOGGER.error("[wsmb] GroovyScript: {}() failed: {}", accessor, e.toString());
                return false;
            }
            if (registrar == null) continue;
            for (Method m : registrar.getClass().getMethods()) {
                if (m.getName().equals("addRegistry") && m.getParameterTypes().length == 1
                        && m.getParameterTypes()[0].isInstance(registry)) {
                    try {
                        m.setAccessible(true);
                        m.invoke(registrar, registry);
                        return true;
                    } catch (Exception e) {
                        WSMB.LOGGER.error("[wsmb] GroovyScript: addRegistry failed: {}", e.toString());
                        return false;
                    }
                }
            }
        }
        WSMB.LOGGER.error("[wsmb] GroovyScript: no compatible registrar found, recipes of this machine cannot be scripted. "
                + "Please report your GroovyScript version.");
        return false;
    }
}
