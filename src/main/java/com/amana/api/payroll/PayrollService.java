package com.amana.api.payroll;

import java.time.LocalDate;
import java.time.YearMonth;
import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.amana.api.common.Errors.BusinessRuleException;
import com.amana.api.common.Errors.NotFoundException;
import com.amana.api.payroll.PayrollDtos.PayrollEntryView;
import com.amana.api.payroll.PayrollDtos.PayrollRunResult;
import com.amana.api.placement.Placement;
import com.amana.api.placement.PlacementRepository;
import com.amana.api.placement.PlacementService;
import com.amana.api.placement.PlacementStatus;
import com.amana.api.pricing.Plan;
import com.amana.api.pricing.PricingService;
import com.amana.api.pricing.PricingService.MonthlyBreakdown;

/**
 * "Salaries paid on time, every month": payroll for workers Amana employs.
 * A run makes one entry per active "We employ for you" placement that started by the end of the month.
 * Running the same month again only adds placements it missed.
 */
@Service
public class PayrollService {

    private final PayrollEntryRepository entries;
    private final PlacementRepository placements;
    private final PlacementService placementService;
    private final PricingService pricing;

    public PayrollService(PayrollEntryRepository entries, PlacementRepository placements,
                          PlacementService placementService, PricingService pricing) {
        this.entries = entries;
        this.placements = placements;
        this.placementService = placementService;
        this.pricing = pricing;
    }

    @Transactional
    public PayrollRunResult run(String period) {
        YearMonth month = YearMonth.parse(period);
        List<Placement> due = placements.findByPlanAndStatusAndStartDateLessThanEqual(
                Plan.EMPLOY_FOR_YOU, PlacementStatus.ACTIVE, month.atEndOfMonth());
        int created = 0;
        int skipped = 0;
        for (Placement p : due) {
            if (entries.existsByPlacementIdAndPeriod(p.getId(), period)) {
                skipped++;
                continue;
            }
            MonthlyBreakdown m = pricing.monthly(p.getMonthlySalary());
            PayrollEntry e = new PayrollEntry();
            e.setPlacement(p);
            e.setPeriod(period);
            e.setGrossSalary(m.grossSalary());
            e.setEmployeePension(m.employeePension());
            e.setEmployerPension(m.employerPension());
            e.setHealthCover(m.healthCover());
            e.setServiceFee(m.serviceFee());
            e.setWorkerNetPay(m.workerNetPay());
            e.setEmployerTotal(m.employerTotal());
            entries.save(e);
            created++;
        }
        List<PayrollEntryView> all = entries.findByPeriodOrderById(period).stream().map(PayrollEntryView::from).toList();
        long total = all.stream().mapToLong(PayrollEntryView::employerTotal).sum();
        return new PayrollRunResult(period, created, skipped, total, all);
    }

    @Transactional(readOnly = true)
    public List<PayrollEntryView> forPeriod(String period) {
        return entries.findByPeriodOrderById(period).stream().map(PayrollEntryView::from).toList();
    }

    @Transactional
    public PayrollEntryView markPaid(Long id) {
        PayrollEntry e = entries.findById(id).orElseThrow(() -> new NotFoundException("Payroll entry", id));
        if (e.getStatus() == PayrollStatus.PAID) {
            throw new BusinessRuleException("Already paid on " + e.getPaidOn());
        }
        e.setStatus(PayrollStatus.PAID);
        e.setPaidOn(LocalDate.now());
        return PayrollEntryView.from(e);
    }

    /** Pay history for one placement; its employer or an admin. */
    @Transactional(readOnly = true)
    public List<PayrollEntryView> forPlacement(Long placementId) {
        placementService.owned(placementId);
        return entries.findByPlacementIdOrderByPeriodDesc(placementId).stream().map(PayrollEntryView::from).toList();
    }
}
