package com.amana.api.payroll;

import java.time.LocalDate;
import java.util.List;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;

public final class PayrollDtos {

    private PayrollDtos() {}

    public record PayrollRunRequest(
            @NotBlank @Pattern(regexp = "^\\d{4}-(0[1-9]|1[0-2])$", message = "must look like 2026-12") String period) {}

    public record PayrollEntryView(
            Long id,
            Long placementId,
            Long workerId,
            String workerName,
            String period,
            long grossSalary,
            long employeePension,
            long employerPension,
            long healthCover,
            long serviceFee,
            long workerNetPay,
            long employerTotal,
            PayrollStatus status,
            LocalDate paidOn) {

        public static PayrollEntryView from(PayrollEntry e) {
            var w = e.getPlacement().getWorker();
            return new PayrollEntryView(e.getId(), e.getPlacement().getId(), w.getId(), w.getFullName(), e.getPeriod(),
                    e.getGrossSalary(), e.getEmployeePension(), e.getEmployerPension(), e.getHealthCover(),
                    e.getServiceFee(), e.getWorkerNetPay(), e.getEmployerTotal(), e.getStatus(), e.getPaidOn());
        }
    }

    /** @param created entries made by this run; placements that already had one are skipped */
    public record PayrollRunResult(String period, int created, int skipped, long totalEmployerBilling,
                                   List<PayrollEntryView> entries) {}
}
