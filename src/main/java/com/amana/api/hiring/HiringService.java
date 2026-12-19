package com.amana.api.hiring;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

import org.springframework.data.domain.Pageable;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.amana.api.common.Errors.BusinessRuleException;
import com.amana.api.common.Errors.NotFoundException;
import com.amana.api.common.PageResponse;
import com.amana.api.hiring.HiringDtos.FollowUpRequest;
import com.amana.api.hiring.HiringDtos.HireRequestCreate;
import com.amana.api.hiring.HiringDtos.HireRequestView;
import com.amana.api.hiring.HiringDtos.TrialComplete;
import com.amana.api.hiring.HiringDtos.TrialCreate;
import com.amana.api.hiring.HiringDtos.TrialView;
import com.amana.api.pricing.PricingService;
import com.amana.api.security.CurrentUser;
import com.amana.api.trial.TrialDay;
import com.amana.api.trial.TrialDayRepository;
import com.amana.api.trial.TrialStatus;
import com.amana.api.user.User;
import com.amana.api.user.UserRepository;
import com.amana.api.worker.Worker;
import com.amana.api.worker.WorkerDtos.WorkerView;
import com.amana.api.worker.WorkerService;
import com.amana.api.worker.WorkerStatus;

/** Hire requests and paid trial days. Employers see only their own; admins see all. */
@Service
public class HiringService {

    private final HireRequestRepository requests;
    private final TrialDayRepository trials;
    private final UserRepository users;
    private final WorkerService workers;
    private final PricingService pricing;
    private final CurrentUser currentUser;
    private final ApplicationEventPublisher events;

    public HiringService(HireRequestRepository requests, TrialDayRepository trials, UserRepository users,
                         WorkerService workers, PricingService pricing, CurrentUser currentUser,
                         ApplicationEventPublisher events) {
        this.requests = requests;
        this.trials = trials;
        this.users = users;
        this.workers = workers;
        this.pricing = pricing;
        this.currentUser = currentUser;
        this.events = events;
    }

    // ---- Requests ----

    @Transactional
    public HireRequestView create(HireRequestCreate req) {
        var employer = users.findById(currentUser.id())
                .orElseThrow(() -> new NotFoundException("User", currentUser.id()));
        if (employer.getPhone() == null) {
            throw new BusinessRuleException("Add your phone number to your profile before requesting a worker");
        }
        HireRequest r = new HireRequest();
        r.setEmployer(employer);
        r.setJobType(req.jobType());
        r.setArea(req.area().trim());
        r.setSchedule(req.schedule().trim());
        r.setDetails(req.details());
        r.setVoiceNoteUrl(req.voiceNoteUrl());
        r.setPlan(req.plan());
        r.setContactPreference(req.contactPreference() == null ? ContactPreference.EMAIL : req.contactPreference());
        requests.save(r);
        // Every operator and manager is emailed once the request is saved.
        events.publishEvent(new HireRequestSubmitted(r.getId()));
        return HireRequestView.from(requests.findById(r.getId()).orElseThrow());
    }

    @Transactional(readOnly = true)
    public List<HireRequestView> mine() {
        return requests.findByEmployerIdOrderByCreatedAtDesc(currentUser.id()).stream()
                .map(HireRequestView::from).toList();
    }

    @Transactional(readOnly = true)
    public HireRequestView get(Long id) {
        HireRequest r = owned(id);
        return currentUser.isStaff() ? HireRequestView.forStaff(r) : HireRequestView.from(r);
    }

    @Transactional
    public HireRequestView cancel(Long id) {
        HireRequest r = owned(id);
        if (r.getStatus() != HireRequestStatus.OPEN) {
            throw new BusinessRuleException("Only an open request can be cancelled");
        }
        r.setStatus(HireRequestStatus.CANCELLED);
        trials.findByHireRequestIdAndStatus(id, TrialStatus.SCHEDULED)
                .forEach(t -> t.setStatus(TrialStatus.CANCELLED));
        return HireRequestView.from(r);
    }

    /** "Meet checked workers": listed workers for the job, those nearby first. */
    @Transactional(readOnly = true)
    public List<WorkerView> matches(Long id) {
        HireRequest r = owned(id);
        return workers.matches(r.getJobType(), r.getArea());
    }

    @Transactional(readOnly = true)
    public PageResponse<HireRequestView> adminList(HireRequestStatus status, boolean awaitingFollowUp, Pageable pageable) {
        var page = awaitingFollowUp
                ? requests.findByStatusAndFollowedUpAtIsNull(HireRequestStatus.OPEN, pageable)
                : status == null ? requests.findAll(pageable) : requests.findByStatus(status, pageable);
        return PageResponse.of(page, HireRequestView::forStaff);
    }

    /** Records that staff contacted the employer, by the way the employer chose. The latest follow-up is kept. */
    @Transactional
    public HireRequestView followUp(Long id, FollowUpRequest req) {
        HireRequest r = owned(id);
        String by = users.findById(currentUser.id()).map(User::getFullName).orElse("Amana");
        r.setFollowedUpAt(Instant.now());
        r.setFollowedUpBy(by);
        r.setFollowUpNote(req.note().trim());
        return HireRequestView.forStaff(r);
    }

    // ---- Trials ----

    @Transactional
    public TrialView scheduleTrial(Long requestId, TrialCreate req) {
        HireRequest r = owned(requestId);
        requireOpen(r);
        Worker w = workers.find(req.workerId());
        if (w.getStatus() != WorkerStatus.LISTED) {
            throw new BusinessRuleException("This worker is not available");
        }
        if (w.getJobType() != r.getJobType()) {
            throw new BusinessRuleException("This worker is a " + w.getJobType().label()
                    + ", but the request is for a " + r.getJobType().label());
        }
        if (trials.existsByWorkerIdAndTrialDateAndStatus(w.getId(), req.date(), TrialStatus.SCHEDULED)) {
            throw new BusinessRuleException("This worker already has a trial on " + req.date());
        }
        TrialDay t = new TrialDay();
        t.setHireRequest(r);
        t.setWorker(w);
        t.setTrialDate(req.date());
        t.setFee(pricing.trialDayFee(w.getMonthlyRate()));
        return TrialView.from(trials.save(t));
    }

    @Transactional(readOnly = true)
    public List<TrialView> trials(Long requestId) {
        owned(requestId);
        return trials.findByHireRequestIdOrderByTrialDateAsc(requestId).stream().map(TrialView::from).toList();
    }

    /** Recorded on or after the trial day. The worker is paid either way. */
    @Transactional
    public TrialView completeTrial(Long trialId, TrialComplete req) {
        TrialDay t = ownedTrial(trialId);
        if (t.getStatus() != TrialStatus.SCHEDULED) {
            throw new BusinessRuleException("This trial is already " + t.getStatus().name().toLowerCase());
        }
        if (t.getTrialDate().isAfter(LocalDate.now())) {
            throw new BusinessRuleException("The trial day has not happened yet");
        }
        t.setStatus(TrialStatus.COMPLETED);
        t.setOutcome(req.outcome());
        t.setFeedback(req.feedback());
        return TrialView.from(t);
    }

    @Transactional
    public TrialView cancelTrial(Long trialId) {
        TrialDay t = ownedTrial(trialId);
        if (t.getStatus() != TrialStatus.SCHEDULED) {
            throw new BusinessRuleException("Only a scheduled trial can be cancelled");
        }
        t.setStatus(TrialStatus.CANCELLED);
        return TrialView.from(t);
    }

    // ---- Helpers ----

    /** The request, if the caller owns it or is staff. Others get a 404, so ids do not leak. */
    HireRequest owned(Long id) {
        HireRequest r = requests.findById(id).orElseThrow(() -> new NotFoundException("Hire request", id));
        if (!currentUser.isStaff() && !r.getEmployer().getId().equals(currentUser.id())) {
            throw new NotFoundException("Hire request", id);
        }
        return r;
    }

    private TrialDay ownedTrial(Long id) {
        TrialDay t = trials.findById(id).orElseThrow(() -> new NotFoundException("Trial", id));
        owned(t.getHireRequest().getId());
        return t;
    }

    static void requireOpen(HireRequest r) {
        if (r.getStatus() != HireRequestStatus.OPEN) {
            throw new BusinessRuleException("This request is " + r.getStatus().name().toLowerCase());
        }
    }
}
