package com.amana.api.hiring;

import java.time.Instant;
import java.time.LocalDate;

import com.amana.api.placement.Placement;
import com.amana.api.placement.PlacementStatus;
import com.amana.api.pricing.Plan;
import com.amana.api.pricing.PricingService;
import com.amana.api.pricing.PricingService.MonthlyBreakdown;
import com.amana.api.trial.TrialDay;
import com.amana.api.trial.TrialOutcome;
import com.amana.api.trial.TrialStatus;
import com.amana.api.worker.JobType;
import com.amana.api.worker.WorkerDtos.WorkerView;

import jakarta.validation.constraints.FutureOrPresent;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

/** Requests, trial days and placements: the "How it works" flow. */
public final class HiringDtos {

    private HiringDtos() {}

    // ---- Requests ----

    public record HireRequestCreate(
            @NotNull JobType jobType,
            @NotBlank String area,
            @NotBlank String schedule,
            @Size(max = 2000) String details,
            String voiceNoteUrl,
            @NotNull Plan plan,
            /** Email when left out. */
            ContactPreference contactPreference) {}

    /** An operator or manager contacted the employer. */
    public record FollowUpRequest(@NotBlank @Size(max = 2000) String note) {}

    public record HireRequestView(
            Long id,
            JobType jobType,
            String role,
            String area,
            String schedule,
            String details,
            String voiceNoteUrl,
            Plan plan,
            String planTitle,
            HireRequestStatus status,
            boolean freeReplacement,
            Long replacingPlacementId,
            Long employerId,
            String employerName,
            String employerEmail,
            String employerPhone,
            ContactPreference contactPreference,
            Instant followedUpAt,
            String followedUpBy,
            /** Staff's own note; null for the employer. */
            String followUpNote,
            Instant createdAt) {

        /** As the employer sees it. */
        public static HireRequestView from(HireRequest r) {
            return of(r, false);
        }

        /** As operators and managers see it, with the follow-up note. */
        public static HireRequestView forStaff(HireRequest r) {
            return of(r, true);
        }

        private static HireRequestView of(HireRequest r, boolean staff) {
            return new HireRequestView(r.getId(), r.getJobType(), r.getJobType().label(), r.getArea(), r.getSchedule(),
                    r.getDetails(), r.getVoiceNoteUrl(), r.getPlan(), r.getPlan().title(), r.getStatus(),
                    r.isFreeReplacement(),
                    r.getReplacingPlacement() == null ? null : r.getReplacingPlacement().getId(),
                    r.getEmployer().getId(), r.getEmployer().getFullName(), r.getEmployer().getEmail(),
                    r.getEmployer().getPhone(), r.getContactPreference(), r.getFollowedUpAt(), r.getFollowedUpBy(),
                    staff ? r.getFollowUpNote() : null, r.getCreatedAt());
        }
    }

    // ---- Trials ----

    public record TrialCreate(@NotNull Long workerId, @NotNull @FutureOrPresent LocalDate date) {}

    public record TrialComplete(@NotNull TrialOutcome outcome, @Size(max = 2000) String feedback) {}

    public record TrialView(Long id, Long hireRequestId, Long workerId, String workerName, LocalDate date, long fee,
                            TrialStatus status, TrialOutcome outcome, String feedback) {

        public static TrialView from(TrialDay t) {
            return new TrialView(t.getId(), t.getHireRequest().getId(), t.getWorker().getId(),
                    t.getWorker().displayName(), t.getTrialDate(), t.getFee(), t.getStatus(), t.getOutcome(),
                    t.getFeedback());
        }
    }

    // ---- Placements ----

    /** {@code monthlySalary} defaults to the worker's listed rate. */
    public record PlacementCreate(@NotNull Long workerId, @NotNull LocalDate startDate, @Positive Long monthlySalary) {}

    public record PlacementEnd(@NotBlank String reason, boolean requestReplacement) {}

    public record PlacementView(
            Long id,
            Long hireRequestId,
            WorkerView worker,
            Plan plan,
            String planTitle,
            LocalDate startDate,
            long monthlySalary,
            long hireFee,
            MonthlyBreakdown monthly,
            LocalDate guaranteeEndsOn,
            PlacementStatus status,
            LocalDate endedOn,
            String endReason,
            Long replacesPlacementId) {

        public static PlacementView from(Placement p, PricingService pricing) {
            boolean active = p.getStatus() == PlacementStatus.ACTIVE;
            return new PlacementView(p.getId(), p.getHireRequest().getId(),
                    WorkerView.from(p.getWorker(), pricing, active),
                    p.getPlan(), p.getPlan().title(), p.getStartDate(), p.getMonthlySalary(), p.getHireFee(),
                    p.getPlan().amanaEmploys() ? pricing.monthly(p.getMonthlySalary()) : null,
                    p.getGuaranteeEndsOn(), p.getStatus(), p.getEndedOn(), p.getEndReason(),
                    p.getReplacesPlacement() == null ? null : p.getReplacesPlacement().getId());
        }
    }

    /**
     * @param reopenedRequestId the request reopened to find a replacement; null if none was asked for
     * @param replacementFree   whether the replacement carries no fee
     */
    public record PlacementEndResult(PlacementView placement, Long reopenedRequestId, boolean replacementFree) {}
}
