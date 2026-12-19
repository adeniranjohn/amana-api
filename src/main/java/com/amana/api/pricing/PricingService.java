package com.amana.api.pricing;

import java.time.LocalDate;
import java.util.Locale;

import org.springframework.stereotype.Service;

import com.amana.api.config.AmanaProperties;

/** All money rules in one place. Amounts are whole naira; percentages round half up. */
@Service
public class PricingService {

    private final AmanaProperties.Pricing pricing;

    public PricingService(AmanaProperties props) {
        this.pricing = props.pricing();
    }

    /** One month of "We employ for you": what the worker gets and what the employer pays. */
    public record MonthlyBreakdown(
            long grossSalary,
            long employeePension,
            long employerPension,
            long healthCover,
            long serviceFee,
            long workerNetPay,
            long employerTotal) {}

    /**
     * @param oneOffFee         charged once at hire (Find, Find and check)
     * @param monthly           the monthly breakdown (We employ for you); null otherwise
     * @param freeReplacementDays days in which a replacement is free; null when always free; 0 when never
     */
    public record Quote(Plan plan, long monthlySalary, long oneOffFee, MonthlyBreakdown monthly,
                        Integer freeReplacementDays, long trialDayFee) {}

    public long hireFee(Plan plan, long monthlySalary) {
        return switch (plan) {
            case FIND -> percent(monthlySalary, pricing.findFeePercent());
            case FIND_AND_CHECK -> percent(monthlySalary, pricing.findAndCheckFeePercent());
            case EMPLOY_FOR_YOU -> 0;
        };
    }

    public MonthlyBreakdown monthly(long grossSalary) {
        long employeePension = percent(grossSalary, pricing.employeePensionPercent());
        long employerPension = percent(grossSalary, pricing.employerPensionPercent());
        long health = pricing.healthCoverMonthly();
        long serviceFee = percent(grossSalary, pricing.serviceFeePercent());
        return new MonthlyBreakdown(
                grossSalary,
                employeePension,
                employerPension,
                health,
                serviceFee,
                grossSalary - employeePension,
                grossSalary + employerPension + health + serviceFee);
    }

    /** A paid trial day is one working day at the worker's monthly rate, rounded up to the next ₦100. */
    public long trialDayFee(long monthlyRate) {
        if (monthlyRate <= 0) {
            return 0;
        }
        long daily = (monthlyRate + pricing.workingDaysPerMonth() - 1) / pricing.workingDaysPerMonth();
        return ((daily + 99) / 100) * 100;
    }

    public Quote quote(Plan plan, long monthlySalary) {
        Integer replacementDays = switch (plan) {
            case FIND -> 0;
            case FIND_AND_CHECK -> pricing.guaranteeDays();
            case EMPLOY_FOR_YOU -> null;
        };
        return new Quote(plan, monthlySalary, hireFee(plan, monthlySalary),
                plan.amanaEmploys() ? monthly(monthlySalary) : null,
                replacementDays, trialDayFee(monthlySalary));
    }

    public LocalDate guaranteeEndsOn(Plan plan, LocalDate startDate) {
        return switch (plan) {
            case FIND -> null;
            case FIND_AND_CHECK -> startDate.plusDays(pricing.guaranteeDays());
            case EMPLOY_FOR_YOU -> null;
        };
    }

    /** Whether ending a placement on {@code today} earns a free replacement. */
    public boolean replacementIsFree(Plan plan, LocalDate guaranteeEndsOn, LocalDate today) {
        return switch (plan) {
            case FIND -> false;
            case FIND_AND_CHECK -> guaranteeEndsOn != null && !today.isAfter(guaranteeEndsOn);
            case EMPLOY_FOR_YOU -> true;
        };
    }

    public static String naira(long amount) {
        return String.format(Locale.US, "₦%,d", amount);
    }

    private static long percent(long amount, int percent) {
        return Math.round(amount * percent / 100.0);
    }
}
