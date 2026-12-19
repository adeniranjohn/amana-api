package com.amana.api.inquiry;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

public interface BusinessInquiryRepository extends JpaRepository<BusinessInquiry, Long> {

    Page<BusinessInquiry> findByStatus(BusinessInquiry.Status status, Pageable pageable);
}
