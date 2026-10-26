package wsmb.machine;

public enum MachineStatus {
    UNFORMED("unformed"), IDLE("idle"), RUNNING("running"), NO_ENERGY("no_energy"), NO_FUEL("no_fuel"),
    NO_POWER("no_power"), OUTPUT_FULL("output_full"), NO_RECIPE("no_recipe");

    public final String key;

    MachineStatus(String key) { this.key = key; }

    public static MachineStatus byIndex(int i) {
        MachineStatus[] v = values();
        return i >= 0 && i < v.length ? v[i] : UNFORMED;
    }
}
