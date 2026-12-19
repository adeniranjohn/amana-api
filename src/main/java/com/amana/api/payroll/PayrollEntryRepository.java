package com.amana.api.payroll;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

public interface PayrollEntryRepository extends JpaRepository<PayrollEntry, Long> {

    boolean existsByPlacementIdAndPeriod(Long placementId, String period);

    List<PayrollEntry> findByPlacementIdOrderByPeriodDesc(Long placementId);

    List<PayrollEntry> findByPeriodOrderById(String period);
}
