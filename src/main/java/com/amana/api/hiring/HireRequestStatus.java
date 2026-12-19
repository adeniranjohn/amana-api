package com.amana.api.hiring;

public enum HireRequestStatus {
    /** Looking: the employer can book trials and hire. */
    OPEN,
    /** A worker was hired. Reopens if the employer asks for a replacement. */
    FILLED,
    CANCELLED
}
