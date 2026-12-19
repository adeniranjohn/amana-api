package com.amana.api.worker;

public enum JobType {
    DRIVER("Driver"),
    HOUSE_HELP("House-help"),
    NANNY("Nanny"),
    COOK("Cook"),
    CLEANER("Cleaner"),
    GUARD("Guard");

    private final String label;

    JobType(String label) {
        this.label = label;
    }

    public String label() {
        return label;
    }
}
