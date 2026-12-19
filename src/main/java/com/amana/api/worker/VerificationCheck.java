package com.amana.api.worker;

import java.time.LocalDate;

import com.amana.api.common.BaseEntity;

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

/** One row per worker and check type, updated in place as the check moves on. */
@Entity
@Table(name = "verification_check")
@Getter
@Setter
@NoArgsConstructor
public class VerificationCheck extends BaseEntity {

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "worker_id")
    private Worker worker;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private CheckType type;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private CheckStatus status = CheckStatus.PENDING;

    /** The day the check was done, shown to employers as "Address visited on 3 Nov". */
    @Column(name = "completed_on")
    private LocalDate completedOn;

    /** Internal notes, such as the guarantor's name. Never shown to employers. */
    @Column(length = 2000)
    private String notes;

    @Column(name = "checked_by")
    private String checkedBy;

    public VerificationCheck(Worker worker, CheckType type) {
        this.worker = worker;
        this.type = type;
    }

    public boolean passed() {
        return status == CheckStatus.PASSED;
    }
}
