package com.amana.api.review;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;

import com.amana.api.common.Names;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public final class ReviewDtos {

    private ReviewDtos() {}

    private static final ZoneId LAGOS = ZoneId.of("Africa/Lagos");

    public record ReviewRequest(
            @NotNull @Min(1) @Max(5) Integer rating,
            @Size(max = 1000) String comment) {}

    public record RejectRequest(@NotBlank @Size(max = 1000) String reason) {}

    /** What the public sees: no ids, the reviewer's short name only. */
    public record PublicReview(int rating, String comment, String reviewerName, LocalDate date) {
        static PublicReview from(WorkerReview r) {
            return new PublicReview(r.getRating(), r.getComment(), Names.shortName(r.getEmployer().getFullName()),
                    r.getCreatedAt().atZone(LAGOS).toLocalDate());
        }
    }

    /** What the employer who wrote it, and admins, see. */
    public record ReviewView(
            Long id,
            Long workerId,
            String workerName,
            Long placementId,
            Long employerId,
            String employerName,
            int rating,
            String comment,
            ReviewStatus status,
            String rejectionReason,
            String moderatedBy,
            Instant moderatedAt,
            Instant createdAt,
            Instant updatedAt) {

        static ReviewView from(WorkerReview r) {
            return new ReviewView(r.getId(), r.getWorker().getId(), r.getWorker().displayName(),
                    r.getPlacement().getId(), r.getEmployer().getId(), r.getEmployer().getFullName(),
                    r.getRating(), r.getComment(), r.getStatus(), r.getRejectionReason(), r.getModeratedBy(),
                    r.getModeratedAt(), r.getCreatedAt(), r.getUpdatedAt());
        }
    }
}
