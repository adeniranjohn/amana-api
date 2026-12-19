package com.amana.api.trial;

import java.time.LocalDate;
import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

public interface TrialDayRepository extends JpaRepository<TrialDay, Long> {

    List<TrialDay> findByHireRequestIdOrderByTrialDateAsc(Long hireRequestId);

    boolean existsByWorkerIdAndTrialDateAndStatus(Long workerId, LocalDate date, TrialStatus status);

    boolean existsByHireRequestIdAndWorkerIdAndStatusAndOutcome(Long hireRequestId, Long workerId,
                                                                TrialStatus status, TrialOutcome outcome);

    List<TrialDay> findByHireRequestIdAndStatus(Long hireRequestId, TrialStatus status);
}
