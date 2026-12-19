package com.amana.api.worker;

import java.time.Instant;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Set;

import com.amana.api.pricing.PricingService;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;

public final class WorkerDtos {

    private WorkerDtos() {}

    private static final DateTimeFormatter DAY_MONTH = DateTimeFormatter.ofPattern("d MMM", Locale.UK);
    private static final DateTimeFormatter DAY_MONTH_YEAR = DateTimeFormatter.ofPattern("d MMM yyyy", Locale.UK);

    /** A check as employers see it. {@code summary} reads like "Address visited on 3 Nov". */
    public record CheckView(CheckType type, String badge, String label, LocalDate completedOn, String summary) {
        static CheckView from(VerificationCheck c) {
            String summary = c.getType().label();
            if (c.getCompletedOn() != null) {
                DateTimeFormatter f = c.getCompletedOn().getYear() == LocalDate.now().getYear() ? DAY_MONTH : DAY_MONTH_YEAR;
                summary += " on " + c.getCompletedOn().format(f);
            }
            return new CheckView(c.getType(), c.getType().badge(), c.getType().label(), c.getCompletedOn(), summary);
        }
    }

    /** Name and phone, shown only to the employer who hired the worker, and to admins. */
    public record Contact(String fullName, String phone) {}

    /**
     * The public profile, shaped for the frontend's WorkerCard. {@code badges} holds VerifiedTier values.
     * {@code contact} is null unless the caller may see it.
     */
    public record WorkerView(
            Long id,
            String displayName,
            String initials,
            JobType jobType,
            String role,
            String area,
            String city,
            int years,
            List<String> languages,
            List<String> badges,
            boolean fullyVerified,
            List<CheckView> checks,
            long monthlyRate,
            String price,
            long trialDayFee,
            Double rating,
            int reviewCount,
            String bio,
            Contact contact) {

        public static WorkerView from(Worker w, PricingService pricing, boolean showContact) {
            List<VerificationCheck> passed = w.getChecks().stream().filter(VerificationCheck::passed)
                    .sorted(Comparator.comparing(VerificationCheck::getType)).toList();
            String display = w.displayName();
            String initials = Arrays.stream(display.split(" "))
                    .map(p -> p.substring(0, 1)).limit(2).reduce("", String::concat);
            return new WorkerView(
                    w.getId(),
                    display,
                    initials,
                    w.getJobType(),
                    w.getJobType().label(),
                    w.getArea(),
                    w.getCity(),
                    w.getYearsExperience(),
                    w.getLanguages().stream().sorted().map(SpokenLanguage::label).toList(),
                    passed.stream().map(c -> c.getType().badge()).toList(),
                    passed.size() == CheckType.values().length,
                    passed.stream().map(CheckView::from).toList(),
                    w.getMonthlyRate(),
                    PricingService.naira(w.getMonthlyRate()) + " / month",
                    pricing.trialDayFee(w.getMonthlyRate()),
                    oneDecimal(w.getRatingAverage()),
                    w.getRatingCount(),
                    w.getBio(),
                    showContact ? new Contact(w.getFullName(), w.getPhone()) : null);
        }
    }

    /** Everything about a check, for admins. */
    public record AdminCheckView(CheckType type, CheckStatus status, LocalDate completedOn, String notes, String checkedBy) {
        static AdminCheckView from(VerificationCheck c) {
            return new AdminCheckView(c.getType(), c.getStatus(), c.getCompletedOn(), c.getNotes(), c.getCheckedBy());
        }
    }

    public record AdminWorkerView(
            Long id,
            String fullName,
            String phone,
            JobType jobType,
            String area,
            String city,
            int yearsExperience,
            Set<SpokenLanguage> languages,
            SpokenLanguage preferredLanguage,
            long monthlyRate,
            String bio,
            String voiceNoteUrl,
            WorkerStatus status,
            boolean meetsListingChecks,
            List<AdminCheckView> checks,
            Double rating,
            int reviewCount,
            Instant createdAt) {

        public static AdminWorkerView from(Worker w) {
            return new AdminWorkerView(w.getId(), w.getFullName(), w.getPhone(), w.getJobType(), w.getArea(),
                    w.getCity(), w.getYearsExperience(), Set.copyOf(w.getLanguages()), w.getPreferredLanguage(),
                    w.getMonthlyRate(), w.getBio(), w.getVoiceNoteUrl(), w.getStatus(), w.meetsListingChecks(),
                    w.getChecks().stream().sorted(Comparator.comparing(VerificationCheck::getType))
                            .map(AdminCheckView::from).toList(),
                    oneDecimal(w.getRatingAverage()), w.getRatingCount(),
                    w.getCreatedAt());
        }
    }

    /** 4.666… becomes 4.7. */
    static Double oneDecimal(Double value) {
        return value == null ? null : Math.round(value * 10) / 10.0;
    }

    public static final String PHONE_REGEX = "^\\+?[0-9 -]{10,16}$";

    /**
     * Someone who wants work, from the join form or WhatsApp. Nothing is saved: it is emailed to the
     * operators, who register the worker once they have talked to them. Workers never pay.
     */
    public record WorkerInterestRequest(
            @NotBlank @Size(max = 200) String fullName,
            @NotBlank @Pattern(regexp = PHONE_REGEX, message = "must be a phone number") String phone,
            @Email String email,
            @NotNull JobType jobType,
            @NotBlank @Size(max = 200) String area,
            SpokenLanguage preferredLanguage,
            @Min(0) @Max(60) Integer yearsExperience,
            @Size(max = 2000) String message,
            String voiceNoteUrl) {}

    public record WorkerInterestResponse(String message) {}

    /** An operator registers a worker after talking to them. The worker starts in checks, not listed. */
    public record WorkerCreateRequest(
            @NotBlank @Size(max = 200) String fullName,
            @NotBlank @Pattern(regexp = PHONE_REGEX, message = "must be a phone number") String phone,
            @NotNull JobType jobType,
            @NotBlank @Size(max = 200) String area,
            String city,
            @Min(0) @Max(60) Integer yearsExperience,
            Set<SpokenLanguage> languages,
            SpokenLanguage preferredLanguage,
            @PositiveOrZero Long monthlyRate,
            @Size(max = 2000) String bio,
            String voiceNoteUrl) {}

    /** Admin edit of a profile. Fields left null are not changed. */
    public record WorkerUpdateRequest(
            String fullName,
            JobType jobType,
            String area,
            String city,
            @Min(0) Integer yearsExperience,
            @Size(min = 1) Set<SpokenLanguage> languages,
            SpokenLanguage preferredLanguage,
            @PositiveOrZero Long monthlyRate,
            @Size(max = 2000) String bio) {}

    public record CheckUpdateRequest(@NotNull CheckStatus status, LocalDate completedOn, @Size(max = 2000) String notes) {}
}
