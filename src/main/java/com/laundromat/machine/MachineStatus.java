package com.laundromat.machine;

import java.util.Set;

public final class MachineStatus {
    public static final String AVAILABLE = "AVAILABLE";
    public static final String RESERVED = "RESERVED";
    public static final String IN_USE = "IN_USE";
    public static final String CYCLE_COMPLETE = "CYCLE_COMPLETE";
    public static final String OUT_OF_SERVICE = "OUT_OF_SERVICE";

    private static final Set<String> ALL = Set.of(AVAILABLE, RESERVED, IN_USE, CYCLE_COMPLETE, OUT_OF_SERVICE);

    private MachineStatus() {}

    public static boolean isValid(String status) {
        return status != null && ALL.contains(status.toUpperCase());
    }
}