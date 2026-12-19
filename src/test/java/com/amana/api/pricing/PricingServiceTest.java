package com.amana.api.pricing;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;
import java.time.LocalDate;
import java.util.List;

import org.junit.jupiter.api.Test;

import com.amana.api.config.AmanaProperties;

class PricingServiceTest {

    private final PricingService pricing = new PricingService(new AmanaProperties(
            new AmanaProperties.Jwt("x".repeat(32), Duration.ofDays(1), "test"),
            null,
            new AmanaProperties.Pricing(10, 25, 30, 10, 8, 5000, 15, 22),
            new AmanaProperties.Cors(List.of()),
            null,
            null));

    @Test
    void hireFeesByPlan() {
        assertThat(pricing.hireFee(Plan.FIND, 120_000)).isEqualTo(12_000);
        assertThat(pricing.hireFee(Plan.FIND_AND_CHECK, 120_000)).isEqualTo(30_000);
        assertThat(pricing.hireFee(Plan.EMPLOY_FOR_YOU, 120_000)).isZero();
    }

    @Test
    void monthlyBreakdownForEmployForYou() {
        var m = pricing.monthly(120_000);
        assertThat(m.employeePension()).isEqualTo(9_600);
        assertThat(m.employerPension()).isEqualTo(12_000);
        assertThat(m.workerNetPay()).isEqualTo(110_400);
        assertThat(m.employerTotal()).isEqualTo(120_000 + 12_000 + 5_000 + 18_000);
    }

    @Test
    void trialDayRoundsUpToNextHundred() {
        assertThat(pricing.trialDayFee(120_000)).isEqualTo(5_500); // 5,455 -> 5,500
        assertThat(pricing.trialDayFee(0)).isZero();
    }

    @Test
    void freeReplacementRules() {
        LocalDate start = LocalDate.of(2026, 12, 1);
        LocalDate ends = pricing.guaranteeEndsOn(Plan.FIND_AND_CHECK, start);
        assertThat(ends).isEqualTo(LocalDate.of(2026, 12, 31));
        assertThat(pricing.replacementIsFree(Plan.FIND_AND_CHECK, ends, ends)).isTrue();
        assertThat(pricing.replacementIsFree(Plan.FIND_AND_CHECK, ends, ends.plusDays(1))).isFalse();
        assertThat(pricing.replacementIsFree(Plan.FIND, null, start)).isFalse();
        assertThat(pricing.replacementIsFree(Plan.EMPLOY_FOR_YOU, null, start.plusYears(1))).isTrue();
    }

    @Test
    void nairaFormat() {
        assertThat(PricingService.naira(120_000)).isEqualTo("₦120,000");
    }
}
