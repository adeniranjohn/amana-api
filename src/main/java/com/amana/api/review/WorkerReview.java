package com.amana.api.review;

import java.time.Instant;

import com.amana.api.common.BaseEntity;
import com.amana.api.placement.Placement;
import com.amana.api.user.User;
import com.amana.api.worker.Worker;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToOne;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/** An employer's rating of a worker they hired. One per placement. Public only once Amana approves it. */
@Entity
@Table(name = "worker_review")
@Getter
@Setter
@NoArgsConstructor
public class WorkerReview extends BaseEntity {

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "worker_id")
    private Worker worker;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "employer_id")
    private User employer;

    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "placement_id", unique = true)
    private Placement placement;

    /** 1 to 5 stars. */
    @Column(nullable = false)
    private int rating;

    @Column(length = 1000)
    private String comment;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private ReviewStatus status = ReviewStatus.PENDING;

    @Column(name = "rejection_reason", length = 1000)
    private String rejectionReason;

    @Column(name = "moderated_by")
    private String moderatedBy;

    @Column(name = "moderated_at")
    private Instant moderatedAt;
}
