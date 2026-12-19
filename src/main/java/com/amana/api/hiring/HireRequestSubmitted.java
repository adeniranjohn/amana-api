package com.amana.api.hiring;

/** Published when an employer posts a request; staff are emailed once it is saved. */
public record HireRequestSubmitted(Long requestId) {}
