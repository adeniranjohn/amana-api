package com.amana.api.placement;

import java.time.LocalDate;

import com.amana.api.common.BaseEntity;
import com.amana.api.hiring.HireRequest;
import com.amana.api.pricing.Plan;
import com.amana.api.user.User;
import com.amana.api.worker.Worker;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/** A worker hired by an employer. The contract step: "We sign the contract and handle pay". */
@Entity
@Table(name = "placement")
@Getter
@Setter
@NoArgsConstructor
public class Placement extends BaseEntity {

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "hire_request_id")
    private HireRequest hireRequest;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "employer_id")
    private User employer;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "worker_id")
    private Worker worker;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private Plan plan;

    @Column(name = "start_date", nullable = false)
    private LocalDate startDate;

    @Column(name = "monthly_salary", nullable = false)
    private long monthlySalary;

    /** One-off fee at hire. Zero on "We employ for you" and on a free replacement. */
    @Column(name = "hire_fee", nullable = false)
    private long hireFee;

    /** Last day a replacement is free on "Find and check"; null on the other plans. */
    @Column(name = "guarantee_ends_on")
    private LocalDate guaranteeEndsOn;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private PlacementStatus status = PlacementStatus.ACTIVE;

    @Column(name = "ended_on")
    private LocalDate endedOn;

    @Column(name = "end_reason", length = 1000)
    private String endReason;

    /** The placement this one replaces, when it came from a replacement. */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "replaces_placement_id")
    private Placement replacesPlacement;
}
