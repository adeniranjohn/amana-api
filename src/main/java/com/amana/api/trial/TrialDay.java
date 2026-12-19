package com.amana.api.trial;

import java.time.LocalDate;

import com.amana.api.common.BaseEntity;
import com.amana.api.hiring.HireRequest;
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

/** A paid trial day. The worker is paid for it whatever the outcome. */
@Entity
@Table(name = "trial_day")
@Getter
@Setter
@NoArgsConstructor
public class TrialDay extends BaseEntity {

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "hire_request_id")
    private HireRequest hireRequest;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "worker_id")
    private Worker worker;

    @Column(name = "trial_date", nullable = false)
    private LocalDate trialDate;

    /** What the employer pays for the day, fixed when booked. */
    @Column(nullable = false)
    private long fee;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private TrialStatus status = TrialStatus.SCHEDULED;

    @Enumerated(EnumType.STRING)
    private TrialOutcome outcome;

    @Column(length = 2000)
    private String feedback;
}
