package com.amana.api.placement;

import java.time.LocalDate;
import java.util.List;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import com.amana.api.pricing.Plan;

public interface PlacementRepository extends JpaRepository<Placement, Long> {

    boolean existsByWorkerIdAndEmployerIdAndStatus(Long workerId, Long employerId, PlacementStatus status);

    List<Placement> findByEmployerIdOrderByCreatedAtDesc(Long employerId);

    Page<Placement> findByStatus(PlacementStatus status, Pageable pageable);

    List<Placement> findByPlanAndStatusAndStartDateLessThanEqual(Plan plan, PlacementStatus status, LocalDate date);
}
