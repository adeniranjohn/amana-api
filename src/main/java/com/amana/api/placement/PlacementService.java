package com.amana.api.placement;

import java.time.LocalDate;
import java.util.List;

import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.amana.api.common.Errors.BusinessRuleException;
import com.amana.api.common.Errors.NotFoundException;
import com.amana.api.common.PageResponse;
import com.amana.api.hiring.HireRequest;
import com.amana.api.hiring.HireRequestRepository;
import com.amana.api.hiring.HireRequestStatus;
import com.amana.api.hiring.HiringDtos.PlacementCreate;
import com.amana.api.hiring.HiringDtos.PlacementEnd;
import com.amana.api.hiring.HiringDtos.PlacementEndResult;
import com.amana.api.hiring.HiringDtos.PlacementView;
import com.amana.api.pricing.PricingService;
import com.amana.api.security.CurrentUser;
import com.amana.api.trial.TrialDayRepository;
import com.amana.api.trial.TrialOutcome;
import com.amana.api.trial.TrialStatus;
import com.amana.api.worker.Worker;
import com.amana.api.worker.WorkerService;
import com.amana.api.worker.WorkerStatus;

/**
 * "Start work": hiring a worker after a good trial day, and ending a placement,
 * with a replacement when the employer asks for one.
 */
@Service
public class PlacementService {

    private final PlacementRepository placements;
    private final HireRequestRepository requests;
    private final TrialDayRepository trials;
    private final WorkerService workers;
    private final PricingService pricing;
    private final CurrentUser currentUser;

    public PlacementService(PlacementRepository placements, HireRequestRepository requests, TrialDayRepository trials,
                            WorkerService workers, PricingService pricing, CurrentUser currentUser) {
        this.placements = placements;
        this.requests = requests;
        this.trials = trials;
        this.workers = workers;
        this.pricing = pricing;
        this.currentUser = currentUser;
    }

    /**
     * Hires a worker on a request. The worker must be listed and must have had a completed trial day
     * on this request that the employer marked HIRE. On a free replacement the hire fee is zero.
     */
    @Transactional
    public PlacementView hire(Long requestId, PlacementCreate req) {
        HireRequest r = ownedRequest(requestId);
        if (r.getStatus() != HireRequestStatus.OPEN) {
            throw new BusinessRuleException("This request is " + r.getStatus().name().toLowerCase());
        }
        Worker w = workers.find(req.workerId());
        if (w.getStatus() != WorkerStatus.LISTED) {
            throw new BusinessRuleException("This worker is not available");
        }
        if (!trials.existsByHireRequestIdAndWorkerIdAndStatusAndOutcome(
                requestId, w.getId(), TrialStatus.COMPLETED, TrialOutcome.HIRE)) {
            throw new BusinessRuleException("Book a trial day with this worker, and mark it HIRE, before hiring");
        }
        if (req.startDate().isBefore(LocalDate.now())) {
            throw new BusinessRuleException("The start date cannot be in the past");
        }

        long salary = req.monthlySalary() != null ? req.monthlySalary() : w.getMonthlyRate();
        Placement p = new Placement();
        p.setHireRequest(r);
        p.setEmployer(r.getEmployer());
        p.setWorker(w);
        p.setPlan(r.getPlan());
        p.setStartDate(req.startDate());
        p.setMonthlySalary(salary);
        p.setHireFee(r.isFreeReplacement() ? 0 : pricing.hireFee(r.getPlan(), salary));
        p.setGuaranteeEndsOn(pricing.guaranteeEndsOn(r.getPlan(), req.startDate()));
        p.setReplacesPlacement(r.getReplacingPlacement());
        placements.save(p);

        w.setStatus(WorkerStatus.HIRED);
        r.setStatus(HireRequestStatus.FILLED);
        r.setFreeReplacement(false);
        trials.findByHireRequestIdAndStatus(requestId, TrialStatus.SCHEDULED)
                .forEach(t -> t.setStatus(TrialStatus.CANCELLED));
        return PlacementView.from(p, pricing);
    }

    /**
     * Ends a placement. The worker goes back on the list if their checks still hold.
     * With {@code requestReplacement}, the original request reopens; the next hire is free
     * within the guarantee on "Find and check", and always on "We employ for you".
     */
    @Transactional
    public PlacementEndResult end(Long id, PlacementEnd req) {
        Placement p = owned(id);
        if (p.getStatus() != PlacementStatus.ACTIVE) {
            throw new BusinessRuleException("This placement has already ended");
        }
        LocalDate today = LocalDate.now();
        p.setStatus(PlacementStatus.ENDED);
        p.setEndedOn(today);
        p.setEndReason(req.reason());

        Worker w = p.getWorker();
        w.setStatus(w.meetsListingChecks() ? WorkerStatus.LISTED : WorkerStatus.IN_CHECKS);

        Long reopened = null;
        boolean free = false;
        if (req.requestReplacement()) {
            HireRequest r = p.getHireRequest();
            free = pricing.replacementIsFree(p.getPlan(), p.getGuaranteeEndsOn(), today);
            r.setStatus(HireRequestStatus.OPEN);
            r.setReplacingPlacement(p);
            r.setFreeReplacement(free);
            reopened = r.getId();
        }
        return new PlacementEndResult(PlacementView.from(p, pricing), reopened, free);
    }

    @Transactional(readOnly = true)
    public List<PlacementView> mine() {
        return placements.findByEmployerIdOrderByCreatedAtDesc(currentUser.id()).stream()
                .map(p -> PlacementView.from(p, pricing)).toList();
    }

    @Transactional(readOnly = true)
    public PlacementView get(Long id) {
        return PlacementView.from(owned(id), pricing);
    }

    @Transactional(readOnly = true)
    public PageResponse<PlacementView> adminList(PlacementStatus status, Pageable pageable) {
        var page = status == null ? placements.findAll(pageable) : placements.findByStatus(status, pageable);
        return PageResponse.of(page, p -> PlacementView.from(p, pricing));
    }

    /** The placement, if the caller is its employer or an admin. */
    public Placement owned(Long id) {
        Placement p = placements.findById(id).orElseThrow(() -> new NotFoundException("Placement", id));
        if (!currentUser.isStaff() && !p.getEmployer().getId().equals(currentUser.id())) {
            throw new NotFoundException("Placement", id);
        }
        return p;
    }

    private HireRequest ownedRequest(Long id) {
        HireRequest r = requests.findById(id).orElseThrow(() -> new NotFoundException("Hire request", id));
        if (!currentUser.isStaff() && !r.getEmployer().getId().equals(currentUser.id())) {
            throw new NotFoundException("Hire request", id);
        }
        return r;
    }
}
