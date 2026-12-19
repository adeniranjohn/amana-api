package com.amana.api.worker;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import com.amana.api.common.Errors.BusinessRuleException;
import com.amana.api.common.Errors.ConflictException;
import com.amana.api.common.Errors.NotFoundException;
import com.amana.api.common.PageResponse;
import com.amana.api.placement.PlacementRepository;
import com.amana.api.placement.PlacementStatus;
import com.amana.api.notify.StaffNotifier;
import com.amana.api.pricing.PricingService;
import com.amana.api.security.CurrentUser;
import com.amana.api.worker.WorkerDtos.AdminWorkerView;
import com.amana.api.worker.WorkerDtos.CheckUpdateRequest;
import com.amana.api.worker.WorkerDtos.WorkerCreateRequest;
import com.amana.api.worker.WorkerDtos.WorkerInterestRequest;
import com.amana.api.worker.WorkerDtos.WorkerInterestResponse;
import com.amana.api.worker.WorkerDtos.WorkerUpdateRequest;
import com.amana.api.worker.WorkerDtos.WorkerView;

import jakarta.persistence.criteria.Predicate;

@Service
public class WorkerService {

    private final WorkerRepository workers;
    private final PlacementRepository placements;
    private final PricingService pricing;
    private final CurrentUser currentUser;
    private final StaffNotifier notifier;

    public WorkerService(WorkerRepository workers, PlacementRepository placements, PricingService pricing,
                         CurrentUser currentUser, StaffNotifier notifier) {
        this.workers = workers;
        this.placements = placements;
        this.pricing = pricing;
        this.currentUser = currentUser;
        this.notifier = notifier;
    }

    public record SearchFilter(JobType jobType, String area, SpokenLanguage language, Integer minYears,
                               Long maxMonthlyRate, Double minRating) {}

    // ---- Public ----

    /** Only listed workers appear in search, and never with contact details. */
    @Transactional(readOnly = true)
    public PageResponse<WorkerView> search(SearchFilter filter, Pageable pageable) {
        return PageResponse.of(workers.findAll(listedMatching(filter), pageable),
                w -> WorkerView.from(w, pricing, false));
    }

    /**
     * A profile is visible when the worker is listed, or to the employer who has hired them.
     * Name and phone show only to that employer and to staff.
     */
    @Transactional(readOnly = true)
    public WorkerView get(Long id) {
        Worker w = find(id);
        boolean canSeeContact = canSeeContact(w);
        if (w.getStatus() != WorkerStatus.LISTED && !canSeeContact) {
            throw new NotFoundException("Worker", id);
        }
        return WorkerView.from(w, pricing, canSeeContact);
    }

    /** Listed workers for a job, those in the same area first, then the most experienced. */
    @Transactional(readOnly = true)
    public List<WorkerView> matches(JobType jobType, String area) {
        String wanted = area == null ? "" : area.trim().toLowerCase();
        return workers.findByStatusAndJobType(WorkerStatus.LISTED, jobType).stream()
                .sorted(Comparator
                        .comparing((Worker w) -> !wanted.isEmpty() && w.getArea().toLowerCase().contains(wanted) ? 0 : 1)
                        .thenComparing(Worker::getYearsExperience, Comparator.reverseOrder()))
                .map(w -> WorkerView.from(w, pricing, false))
                .toList();
    }

    /**
     * Passes a worker's interest to the operators by email. Nothing is saved; an operator registers
     * the worker after talking to them (see {@link #create}).
     */
    @Transactional(readOnly = true)
    public WorkerInterestResponse interest(WorkerInterestRequest req) {
        String phone = normalisePhone(req.phone());
        if (workers.existsByPhone(phone)) {
            throw new ConflictException("This phone number is already registered with Amana. We will be in touch.");
        }
        notifier.workerInterest(req, phone);
        return new WorkerInterestResponse(
                "Thank you. Someone from Amana will contact you soon to talk about the checks and training.");
    }
    // ---- Operators and managers ----

    /** Registers a worker an operator has spoken to. They start with every check pending, and are not listed. */
    @Transactional
    public AdminWorkerView create(WorkerCreateRequest req) {
        String phone = normalisePhone(req.phone());
        if (workers.existsByPhone(phone)) {
            throw new ConflictException("A worker with this phone number is already registered");
        }
        Worker w = new Worker();
        w.setFullName(req.fullName().trim());
        w.setPhone(phone);
        w.setJobType(req.jobType());
        w.setArea(req.area().trim());
        if (StringUtils.hasText(req.city())) w.setCity(req.city().trim());
        w.setYearsExperience(req.yearsExperience() == null ? 0 : req.yearsExperience());
        SpokenLanguage preferred = req.preferredLanguage() == null ? SpokenLanguage.ENGLISH : req.preferredLanguage();
        w.setPreferredLanguage(preferred);
        if (req.languages() != null) w.getLanguages().addAll(req.languages());
        w.getLanguages().add(preferred);
        if (req.monthlyRate() != null) w.setMonthlyRate(req.monthlyRate());
        if (req.bio() != null) w.setBio(req.bio());
        w.setVoiceNoteUrl(req.voiceNoteUrl());
        w.setStatus(WorkerStatus.APPLIED);
        for (CheckType type : CheckType.values()) {
            w.checkOrCreate(type);
        }
        return AdminWorkerView.from(workers.save(w));
    }

    @Transactional(readOnly = true)
    public PageResponse<AdminWorkerView> adminList(WorkerStatus status, Pageable pageable) {
        var page = status == null ? workers.findAll(pageable) : workers.findByStatus(status, pageable);
        return PageResponse.of(page, AdminWorkerView::from);
    }

    @Transactional(readOnly = true)
    public AdminWorkerView adminGet(Long id) {
        return AdminWorkerView.from(find(id));
    }

    @Transactional
    public AdminWorkerView update(Long id, WorkerUpdateRequest req) {
        Worker w = find(id);
        if (StringUtils.hasText(req.fullName())) w.setFullName(req.fullName().trim());
        if (req.jobType() != null) w.setJobType(req.jobType());
        if (StringUtils.hasText(req.area())) w.setArea(req.area().trim());
        if (StringUtils.hasText(req.city())) w.setCity(req.city().trim());
        if (req.yearsExperience() != null) w.setYearsExperience(req.yearsExperience());
        if (req.languages() != null) {
            w.getLanguages().clear();
            w.getLanguages().addAll(req.languages());
        }
        if (req.preferredLanguage() != null) w.setPreferredLanguage(req.preferredLanguage());
        if (req.monthlyRate() != null) w.setMonthlyRate(req.monthlyRate());
        if (req.bio() != null) w.setBio(req.bio());
        return AdminWorkerView.from(w);
    }

    /**
     * Records a check result. A worker who loses a required check is taken off the list at once;
     * passing checks never lists anyone automatically: an operator does that.
     */
    @Transactional
    public AdminWorkerView updateCheck(Long id, CheckType type, CheckUpdateRequest req, String adminName) {
        Worker w = find(id);
        VerificationCheck check = w.checkOrCreate(type);
        check.setStatus(req.status());
        check.setCompletedOn(req.status() == CheckStatus.PENDING ? null
                : req.completedOn() != null ? req.completedOn() : LocalDate.now());
        if (req.notes() != null) check.setNotes(req.notes());
        check.setCheckedBy(adminName);

        if (w.getStatus() == WorkerStatus.APPLIED) {
            w.setStatus(WorkerStatus.IN_CHECKS);
        } else if (w.getStatus() == WorkerStatus.LISTED && !w.meetsListingChecks()) {
            w.setStatus(WorkerStatus.IN_CHECKS);
        }
        return AdminWorkerView.from(w);
    }

    @Transactional
    public AdminWorkerView list(Long id) {
        Worker w = find(id);
        if (w.getStatus() == WorkerStatus.HIRED) {
            throw new BusinessRuleException("This worker is in an active placement");
        }
        List<String> missing = new ArrayList<>();
        for (CheckType t : CheckType.values()) {
            if (t.requiredForListing() && !w.passedChecks().contains(t)) missing.add(t.label());
        }
        if (!missing.isEmpty()) {
            throw new BusinessRuleException("Not listed yet. Still needed: " + String.join(", ", missing));
        }
        if (w.getMonthlyRate() <= 0) {
            throw new BusinessRuleException("Set a monthly rate before listing");
        }
        w.setStatus(WorkerStatus.LISTED);
        return AdminWorkerView.from(w);
    }

    @Transactional
    public AdminWorkerView deactivate(Long id) {
        Worker w = find(id);
        if (w.getStatus() == WorkerStatus.HIRED) {
            throw new BusinessRuleException("End the worker's placement first");
        }
        w.setStatus(WorkerStatus.INACTIVE);
        return AdminWorkerView.from(w);
    }

    // ---- Helpers ----

    public Worker find(Long id) {
        return workers.findById(id).orElseThrow(() -> new NotFoundException("Worker", id));
    }

    private boolean canSeeContact(Worker w) {
        if (currentUser.isStaff()) {
            return true;
        }
        Long viewer = currentUser.idOrNull();
        return viewer != null && placements.existsByWorkerIdAndEmployerIdAndStatus(w.getId(), viewer, PlacementStatus.ACTIVE);
    }

    private static Specification<Worker> listedMatching(SearchFilter f) {
        return (root, query, cb) -> {
            List<Predicate> p = new ArrayList<>();
            p.add(cb.equal(root.get("status"), WorkerStatus.LISTED));
            if (f.jobType() != null) p.add(cb.equal(root.get("jobType"), f.jobType()));
            if (StringUtils.hasText(f.area())) {
                p.add(cb.like(cb.lower(root.get("area")), "%" + f.area().trim().toLowerCase() + "%"));
            }
            if (f.language() != null) p.add(cb.isMember(f.language(), root.get("languages")));
            if (f.minYears() != null) p.add(cb.greaterThanOrEqualTo(root.get("yearsExperience"), f.minYears()));
            if (f.maxMonthlyRate() != null) p.add(cb.lessThanOrEqualTo(root.get("monthlyRate"), f.maxMonthlyRate()));
            if (f.minRating() != null) p.add(cb.greaterThanOrEqualTo(root.get("ratingAverage"), f.minRating()));
            return cb.and(p.toArray(Predicate[]::new));
        };
    }

    /** Stores Nigerian numbers one way: 0803 123 4567 becomes +2348031234567. */
    static String normalisePhone(String raw) {
        String digits = raw.replaceAll("[\\s-]", "");
        if (digits.startsWith("0") && digits.length() == 11) {
            return "+234" + digits.substring(1);
        }
        if (digits.startsWith("234")) {
            return "+" + digits;
        }
        return digits;
    }
}
