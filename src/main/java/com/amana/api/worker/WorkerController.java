package com.amana.api.worker;

import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.amana.api.common.PageResponse;
import com.amana.api.review.ReviewDtos.PublicReview;
import com.amana.api.review.ReviewService;
import com.amana.api.worker.WorkerDtos.WorkerInterestRequest;
import com.amana.api.worker.WorkerDtos.WorkerInterestResponse;
import com.amana.api.worker.WorkerDtos.WorkerView;

import jakarta.validation.Valid;

/** Public worker endpoints: browsing checked workers, and sending interest in working with Amana. */
@RestController
public class WorkerController {

    private final WorkerService workers;
    private final ReviewService reviews;

    public WorkerController(WorkerService workers, ReviewService reviews) {
        this.workers = workers;
        this.reviews = reviews;
    }

    @GetMapping("/api/workers")
    public PageResponse<WorkerView> search(
            @RequestParam(required = false) JobType jobType,
            @RequestParam(required = false) String area,
            @RequestParam(required = false) SpokenLanguage language,
            @RequestParam(required = false) Integer minYears,
            @RequestParam(required = false) Long maxMonthlyRate,
            @RequestParam(required = false) Double minRating,
            @PageableDefault(size = 20, sort = "yearsExperience", direction = Sort.Direction.DESC) Pageable pageable) {
        return workers.search(
                new WorkerService.SearchFilter(jobType, area, language, minYears, maxMonthlyRate, minRating), pageable);
    }

    /** Approved reviews only, newest first. */
    @GetMapping("/api/workers/{id}/reviews")
    public PageResponse<PublicReview> reviews(
            @PathVariable Long id,
            @PageableDefault(size = 20, sort = "createdAt", direction = Sort.Direction.DESC) Pageable pageable) {
        return reviews.publicReviews(id, pageable);
    }

    @GetMapping("/api/workers/{id}")
    public WorkerView get(@PathVariable Long id) {
        return workers.get(id);
    }

    /**
     * Someone wants work: from the join form, or the WhatsApp integration after a first voice note.
     * Nothing is saved; the details are emailed to the operators, who register the worker.
     * 202 once the email is sent; 503 if it could not be.
     */
    @PostMapping("/api/worker-applications")
    @ResponseStatus(HttpStatus.ACCEPTED)
    public WorkerInterestResponse interest(@Valid @RequestBody WorkerInterestRequest req) {
        return workers.interest(req);
    }
}
