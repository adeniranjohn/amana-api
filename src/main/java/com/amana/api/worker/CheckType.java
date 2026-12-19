package com.amana.api.worker;

/**
 * The checks shown as badges. {@code badge} matches the frontend's VerifiedTier
 * ('id' | 'guarantor' | 'address' | 'trained'); a worker with all four passed also gets 'full'.
 */
public enum CheckType {
    IDENTITY("Identity checked", "id", true),
    GUARANTOR("Guarantor confirmed", "guarantor", true),
    ADDRESS("Address visited", "address", true),
    TRAINING("Amana trained", "trained", false);

    public static final String FULL_BADGE = "full";

    private final String label;
    private final String badge;
    private final boolean requiredForListing;

    CheckType(String label, String badge, boolean requiredForListing) {
        this.label = label;
        this.badge = badge;
        this.requiredForListing = requiredForListing;
    }

    public String label() {
        return label;
    }

    public String badge() {
        return badge;
    }

    public boolean requiredForListing() {
        return requiredForListing;
    }
}
