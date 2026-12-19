package com.amana.api.review;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import com.amana.api.common.Errors.BusinessRuleException;
import com.amana.api.common.Errors.NotFoundException;
import com.amana.api.common.PageResponse;
import com.amana.api.placement.Placement;
import com.amana.api.placement.PlacementService;
import com.amana.api.review.ReviewDtos.PublicReview;
import com.amana.api.review.ReviewDtos.ReviewRequest;
import com.amana.api.review.ReviewDtos.ReviewView;
import com.amana.api.security.CurrentUser;
import com.amana.api.worker.Worker;
import com.amana.api.worker.WorkerService;

/**
 * Employers rate workers they have hired, once per placement. Each new or edited review waits for
 * Amana to approve it; only approved reviews are public and count towards the worker's rating.
 */
@Service
public class ReviewService {

    private final WorkerReviewRepository reviews;
    private final PlacementService placements;
    private final WorkerService workers;
    private final CurrentUser currentUser;

    public ReviewService(WorkerReviewRepository reviews, PlacementService placements, WorkerService workers,
                         CurrentUser currentUser) {
        this.reviews = reviews;
        this.placements = placements;
        this.workers = workers;
        this.currentUser = currentUser;
    }

    // ---- Employer ----

    /**
     * Creates the review for a placement, or edits it. Any edit, even of an approved review,
     * sends it back for approval and takes it out of the public rating until then.
     */
    @Transactional
    public ReviewView submit(Long placementId, ReviewRequest req) {
        Placement p = placements.owned(placementId);
        if (!p.getEmployer().getId().equals(currentUser.id())) {
            throw new BusinessRuleException("Only the employer who hired this worker can rate them");
        }
        if (p.getStartDate().isAfter(LocalDate.now())) {
            throw new BusinessRuleException("You can rate this worker once they have started work");
        }
        WorkerReview r = reviews.findByPlacementId(placementId).orElseGet(() -> {
            WorkerReview created = new WorkerReview();
            created.setPlacement(p);
            created.setWorker(p.getWorker());
            created.setEmployer(p.getEmployer());
            return created;
        });
        boolean wasApproved = r.getStatus() == ReviewStatus.APPROVED && r.getId() != null;
        r.setRating(req.rating());
        r.setComment(StringUtils.hasText(req.comment()) ? req.comment().trim() : null);
        r.setStatus(ReviewStatus.PENDING);
        r.setRejectionReason(null);
        r.setModeratedBy(null);
        r.setModeratedAt(null);
        reviews.save(r);
        if (wasApproved) {
            recomputeRating(r.getWorker());
        }
        return ReviewView.from(r);
    }

    @Transactional(readOnly = true)
    public ReviewView forPlacement(Long placementId) {
        placements.owned(placementId);
        return reviews.findByPlacementId(placementId).map(ReviewView::from)
                .orElseThrow(() -> new NotFoundException("Review for placement", placementId));
    }

    @Transactional(readOnly = true)
    public List<ReviewView> mine() {
        return reviews.findByEmployerIdOrderByCreatedAtDesc(currentUser.id()).stream().map(ReviewView::from).toList();
    }

    // ---- Public ----

    /** Approved reviews for a worker whose profile the caller can see. */
    @Transactional(readOnly = true)
    public PageResponse<PublicReview> publicReviews(Long workerId, Pageable pageable) {
        workers.get(workerId);
        return PageResponse.of(reviews.findByWorkerIdAndStatus(workerId, ReviewStatus.APPROVED, pageable),
                PublicReview::from);
    }

    // ---- Admin ----

    @Transactional(readOnly = true)
    public PageResponse<ReviewView> adminList(ReviewStatus status, Pageable pageable) {
        var page = status == null ? reviews.findAll(pageable) : reviews.findByStatus(status, pageable);
        return PageResponse.of(page, ReviewView::from);
    }

    @Transactional
    public ReviewView approve(Long id, String adminName) {
        WorkerReview r = find(id);
        if (r.getStatus() == ReviewStatus.APPROVED) {
            throw new BusinessRuleException("This review is already approved");
        }
        moderate(r, ReviewStatus.APPROVED, null, adminName);
        return ReviewView.from(r);
    }

    /** Rejecting an approved review takes it down. */
    @Transactional
    public ReviewView reject(Long id, String reason, String adminName) {
        WorkerReview r = find(id);
        if (r.getStatus() == ReviewStatus.REJECTED) {
            throw new BusinessRuleException("This review is already rejected");
        }
        moderate(r, ReviewStatus.REJECTED, reason.trim(), adminName);
        return ReviewView.from(r);
    }

    // ---- Helpers ----

    private void moderate(WorkerReview r, ReviewStatus status, String reason, String adminName) {
        boolean ratingChanges = r.getStatus() == ReviewStatus.APPROVED || status == ReviewStatus.APPROVED;
        r.setStatus(status);
        r.setRejectionReason(reason);
        r.setModeratedBy(adminName);
        r.setModeratedAt(Instant.now());
        if (ratingChanges) {
            recomputeRating(r.getWorker());
        }
    }

    private void recomputeRating(Worker w) {
        reviews.flush();
        w.setRatingCount((int) reviews.countByWorkerIdAndStatus(w.getId(), ReviewStatus.APPROVED));
        w.setRatingAverage(reviews.averageRating(w.getId(), ReviewStatus.APPROVED));
    }

    private WorkerReview find(Long id) {
        return reviews.findById(id).orElseThrow(() -> new NotFoundException("Review", id));
    }
}
