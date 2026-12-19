package com.amana.api.hiring;

import java.util.List;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

public interface HireRequestRepository extends JpaRepository<HireRequest, Long> {

    List<HireRequest> findByEmployerIdOrderByCreatedAtDesc(Long employerId);

    Page<HireRequest> findByStatus(HireRequestStatus status, Pageable pageable);

    /** Open requests no operator has followed up yet. */
    Page<HireRequest> findByStatusAndFollowedUpAtIsNull(HireRequestStatus status, Pageable pageable);

    long countByStatusAndFollowedUpAtIsNull(HireRequestStatus status);
}
