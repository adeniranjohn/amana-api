package com.amana.api.review;

import java.util.List;
import java.util.Optional;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface WorkerReviewRepository extends JpaRepository<WorkerReview, Long> {

    Optional<WorkerReview> findByPlacementId(Long placementId);

    List<WorkerReview> findByEmployerIdOrderByCreatedAtDesc(Long employerId);

    Page<WorkerReview> findByWorkerIdAndStatus(Long workerId, ReviewStatus status, Pageable pageable);

    Page<WorkerReview> findByStatus(ReviewStatus status, Pageable pageable);

    long countByWorkerIdAndStatus(Long workerId, ReviewStatus status);

    @Query("select avg(r.rating) from WorkerReview r where r.worker.id = :workerId and r.status = :status")
    Double averageRating(@Param("workerId") Long workerId, @Param("status") ReviewStatus status);
}
