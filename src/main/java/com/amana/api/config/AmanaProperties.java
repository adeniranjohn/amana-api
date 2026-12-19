package com.amana.api.config;

import java.time.Duration;
import java.util.List;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Every business number lives here so it can change without a code change.
 * Money is in whole naira.
 */
@ConfigurationProperties("amana")
public record AmanaProperties(Jwt jwt, Admin admin, Pricing pricing, Cors cors, Google google, Mail mail) {

    public record Jwt(String secret, Duration ttl, String issuer) {}

    /** The OAuth client ID from Google Cloud Console. Google sign-in is off while it is empty. */
    public record Google(String clientId) {}

    /** The first platform manager, created at startup if that email has no account yet. */
    public record Admin(String email, String password, String fullName) {}

    /**
     * @param findFeePercent         "Find": one-off fee on hire, percent of one month's salary
     * @param findAndCheckFeePercent "Find and check": one-off fee, percent of one month's salary
     * @param guaranteeDays          days after the start date in which a replacement is free on "Find and check"
     * @param employerPensionPercent employer pension, percent of salary (Pension Reform Act 2014 minimum: 10)
     * @param employeePensionPercent employee pension, percent of salary (minimum: 8)
     * @param healthCoverMonthly     monthly health cover per worker on "We employ for you"
     * @param serviceFeePercent      Amana's monthly service fee on "We employ for you", percent of salary
     * @param workingDaysPerMonth    used to price a paid trial day from the monthly rate
     */
    public record Pricing(
            int findFeePercent,
            int findAndCheckFeePercent,
            int guaranteeDays,
            int employerPensionPercent,
            int employeePensionPercent,
            long healthCoverMonthly,
            int serviceFeePercent,
            int workingDaysPerMonth) {}

    public record Cors(List<String> allowedOrigins) {}

    /**
     * Outgoing email over SMTP. While {@code host} is empty, emails are written to the log instead of sent.
     *
     * @param from   the sender address, e.g. Amana &lt;no-reply@amana.com&gt;
     * @param appUrl the frontend's address, for links in emails
     */
    public record Mail(String host, int port, String username, String password, boolean starttls, String from,
                       String appUrl) {}
}
