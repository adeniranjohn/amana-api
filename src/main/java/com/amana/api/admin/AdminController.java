package com.amana.api.admin;

import java.util.List;

import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.amana.api.common.PageResponse;
import com.amana.api.hiring.HireRequestStatus;
import com.amana.api.hiring.HiringDtos.FollowUpRequest;
import com.amana.api.hiring.HiringDtos.HireRequestView;
import com.amana.api.hiring.HiringDtos.PlacementView;
import com.amana.api.hiring.HiringService;
import com.amana.api.inquiry.BusinessInquiry;
import com.amana.api.inquiry.InquiryService;
import com.amana.api.inquiry.InquiryService.InquiryStatusUpdate;
import com.amana.api.inquiry.InquiryService.InquiryView;
import com.amana.api.payroll.PayrollDtos.PayrollEntryView;
import com.amana.api.payroll.PayrollDtos.PayrollRunRequest;
import com.amana.api.payroll.PayrollDtos.PayrollRunResult;
import com.amana.api.payroll.PayrollService;
import com.amana.api.placement.PlacementService;
import com.amana.api.placement.PlacementStatus;

import jakarta.validation.Valid;

/**
 * Operations: requests and follow-ups, placements (operators and managers); payroll and business inquiries
 * (managers only, see SecurityConfig). Workers: AdminWorkerController. Staff: StaffController.
 */
@RestController
@RequestMapping("/api/admin")
public class AdminController {

    private final HiringService hiring;
    private final PlacementService placements;
    private final PayrollService payroll;
    private final InquiryService inquiries;

    public AdminController(HiringService hiring, PlacementService placements, PayrollService payroll,
                           InquiryService inquiries) {
        this.hiring = hiring;
        this.placements = placements;
        this.payroll = payroll;
        this.inquiries = inquiries;
    }

    /** With {@code awaitingFollowUp=true}: open requests nobody has contacted yet. */
    @GetMapping("/hire-requests")
    public PageResponse<HireRequestView> hireRequests(
            @RequestParam(required = false) HireRequestStatus status,
            @RequestParam(defaultValue = "false") boolean awaitingFollowUp,
            @PageableDefault(size = 50, sort = "createdAt", direction = Sort.Direction.DESC) Pageable pageable) {
        return hiring.adminList(status, awaitingFollowUp, pageable);
    }

    @PostMapping("/hire-requests/{id}/follow-up")
    public HireRequestView followUp(@PathVariable Long id, @Valid @RequestBody FollowUpRequest req) {
        return hiring.followUp(id, req);
    }

    @GetMapping("/placements")
    public PageResponse<PlacementView> placements(
            @RequestParam(required = false) PlacementStatus status,
            @PageableDefault(size = 50, sort = "createdAt", direction = Sort.Direction.DESC) Pageable pageable) {
        return placements.adminList(status, pageable);
    }

    @PostMapping("/payroll/runs")
    public PayrollRunResult runPayroll(@Valid @RequestBody PayrollRunRequest req) {
        return payroll.run(req.period());
    }

    @GetMapping("/payroll")
    public List<PayrollEntryView> payroll(@RequestParam String period) {
        return payroll.forPeriod(period);
    }

    @PostMapping("/payroll/{id}/mark-paid")
    public PayrollEntryView markPaid(@PathVariable Long id) {
        return payroll.markPaid(id);
    }

    @GetMapping("/business-inquiries")
    public PageResponse<InquiryView> inquiries(
            @RequestParam(required = false) BusinessInquiry.Status status,
            @PageableDefault(size = 50, sort = "createdAt", direction = Sort.Direction.DESC) Pageable pageable) {
        return inquiries.list(status, pageable);
    }

    @PatchMapping("/business-inquiries/{id}")
    public InquiryView updateInquiry(@PathVariable Long id, @Valid @RequestBody InquiryStatusUpdate req) {
        return inquiries.updateStatus(id, req.status());
    }
}
