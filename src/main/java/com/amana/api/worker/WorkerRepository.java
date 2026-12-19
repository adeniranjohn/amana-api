package com.amana.api.worker;

import java.util.List;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

public interface WorkerRepository extends JpaRepository<Worker, Long>, JpaSpecificationExecutor<Worker> {

    boolean existsByPhone(String phone);

    Page<Worker> findByStatus(WorkerStatus status, Pageable pageable);

    List<Worker> findByStatusAndJobType(WorkerStatus status, JobType jobType);
}
