package wsmb.registry;

import java.util.HashMap;
import java.util.Map;
import wsmb.api.IMachineBehavior;

public final class BehaviorRegistry {
    public static final String DEFAULT = "wsmb:processing";
    private static final Map<String, IMachineBehavior> BEHAVIORS = new HashMap<>();

    static {
        BEHAVIORS.put(DEFAULT, new IMachineBehavior() {});
    }

    private BehaviorRegistry() {}

    public static synchronized void register(String id, IMachineBehavior behavior) {
        BEHAVIORS.put(id, behavior);
    }

    public static synchronized boolean has(String id) {
        return BEHAVIORS.containsKey(id);
    }

    public static synchronized IMachineBehavior get(String id) {
        IMachineBehavior b = id == null ? null : BEHAVIORS.get(id);
        return b != null ? b : BEHAVIORS.get(DEFAULT);
    }
}
