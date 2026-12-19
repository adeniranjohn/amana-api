package com.amana.api.pricing;

/** The three ways to hire, as shown on the landing page. */
public enum Plan {
    FIND("Find",
            "Browse checked workers and hire directly. You pay a small fee only when you hire."),
    FIND_AND_CHECK("Find and check",
            "We check identity, guarantor and address for you. One fee, and a free replacement for 30 days."),
    EMPLOY_FOR_YOU("We employ for you",
            "One contract and one monthly price. We pay your worker, their pension and health cover, and send a replacement when needed.");

    private final String title;
    private final String description;

    Plan(String title, String description) {
        this.title = title;
        this.description = description;
    }

    public String title() {
        return title;
    }

    public String description() {
        return description;
    }

    /** Amana is the employer of record and runs payroll. */
    public boolean amanaEmploys() {
        return this == EMPLOY_FOR_YOU;
    }
}
