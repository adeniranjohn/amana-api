package com.amana.api.review;

public enum ReviewStatus {
    /** Waiting for Amana. Not public. */
    PENDING,
    /** Public, and counted in the worker's rating. */
    APPROVED,
    /** Not public. The employer sees the reason and can edit and resubmit. */
    REJECTED
}
