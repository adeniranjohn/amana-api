package com.amana.api.inquiry;

import java.time.Instant;

import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.amana.api.common.Errors.NotFoundException;
import com.amana.api.common.PageResponse;
import com.amana.api.inquiry.BusinessInquiry.OrganisationType;
import com.amana.api.inquiry.BusinessInquiry.Status;
import com.amana.api.worker.WorkerDtos;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

@Service
public class InquiryService {

    public record InquiryCreate(
            @NotBlank String contactName,
            String organisationName,
            @NotNull OrganisationType organisationType,
            @NotBlank @Pattern(regexp = WorkerDtos.PHONE_REGEX, message = "must be a phone number") String phone,
            @Email String email,
            @Positive Integer workersNeeded,
            @Size(max = 2000) String message) {}

    public record InquiryView(Long id, String contactName, String organisationName, OrganisationType organisationType,
                              String phone, String email, Integer workersNeeded, String message, Status status,
                              Instant createdAt) {
        static InquiryView from(BusinessInquiry b) {
            return new InquiryView(b.getId(), b.getContactName(), b.getOrganisationName(), b.getOrganisationType(),
                    b.getPhone(), b.getEmail(), b.getWorkersNeeded(), b.getMessage(), b.getStatus(), b.getCreatedAt());
        }
    }

    public record InquiryStatusUpdate(@NotNull Status status) {}

    private final BusinessInquiryRepository inquiries;

    public InquiryService(BusinessInquiryRepository inquiries) {
        this.inquiries = inquiries;
    }

    @Transactional
    public InquiryView create(InquiryCreate req) {
        BusinessInquiry b = new BusinessInquiry();
        b.setContactName(req.contactName().trim());
        b.setOrganisationName(req.organisationName());
        b.setOrganisationType(req.organisationType());
        b.setPhone(req.phone().trim());
        b.setEmail(req.email());
        b.setWorkersNeeded(req.workersNeeded());
        b.setMessage(req.message());
        return InquiryView.from(inquiries.save(b));
    }

    @Transactional(readOnly = true)
    public PageResponse<InquiryView> list(Status status, Pageable pageable) {
        var page = status == null ? inquiries.findAll(pageable) : inquiries.findByStatus(status, pageable);
        return PageResponse.of(page, InquiryView::from);
    }

    @Transactional
    public InquiryView updateStatus(Long id, Status status) {
        BusinessInquiry b = inquiries.findById(id).orElseThrow(() -> new NotFoundException("Inquiry", id));
        b.setStatus(status);
        return InquiryView.from(b);
    }
}
