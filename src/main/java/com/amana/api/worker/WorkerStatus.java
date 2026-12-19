package com.amana.api.worker;

public enum WorkerStatus {
    /** Joined on WhatsApp; no checks done yet. */
    APPLIED,
    /** At least one check has been recorded, but the worker is not listed. */
    IN_CHECKS,
    /** Identity, guarantor and address passed: employers can see and book them. */
    LISTED,
    /** In an active placement. Hidden from search. */
    HIRED,
    /** Removed by an admin. */
    INACTIVE
}
