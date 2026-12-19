package com.amana.api.review;

import java.util.List;

import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.amana.api.common.PageResponse;
import com.amana.api.review.ReviewDtos.RejectRequest;
import com.amana.api.review.ReviewDtos.ReviewRequest;
import com.amana.api.review.ReviewDtos.ReviewView;

import jakarta.validation.Valid;

/** Employers rate the workers they hired; Amana approves or rejects each review. */
@RestController
public class ReviewController {

    private final ReviewService reviews;

    public ReviewController(ReviewService reviews) {
        this.reviews = reviews;
    }

    // ---- Employer ----

    /** Rate the worker on this placement, or change the rating. Either way it waits for Amana's approval. */
    @PutMapping("/api/placements/{id}/review")
    public ReviewView submit(@PathVariable Long id, @Valid @RequestBody ReviewRequest req) {
        return reviews.submit(id, req);
    }

    @GetMapping("/api/placements/{id}/review")
    public ReviewView forPlacement(@PathVariable Long id) {
        return reviews.forPlacement(id);
    }

    @GetMapping("/api/reviews")
    public List<ReviewView> mine() {
        return reviews.mine();
    }

    // ---- Admin ----

    @GetMapping("/api/admin/reviews")
    public PageResponse<ReviewView> moderationQueue(
            @RequestParam(required = false, defaultValue = "PENDING") ReviewStatus status,
            @PageableDefault(size = 50, sort = "createdAt", direction = Sort.Direction.ASC) Pageable pageable) {
        return reviews.adminList(status, pageable);
    }

    @PostMapping("/api/admin/reviews/{id}/approve")
    public ReviewView approve(@PathVariable Long id, @AuthenticationPrincipal Jwt admin) {
        return reviews.approve(id, admin.getClaimAsString("name"));
    }

    @PostMapping("/api/admin/reviews/{id}/reject")
    public ReviewView reject(@PathVariable Long id, @Valid @RequestBody RejectRequest req,
                             @AuthenticationPrincipal Jwt admin) {
        return reviews.reject(id, req.reason(), admin.getClaimAsString("name"));
    }
}
