package com.amana.api.hiring;

import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.amana.api.hiring.HiringDtos.HireRequestCreate;
import com.amana.api.hiring.HiringDtos.HireRequestView;
import com.amana.api.hiring.HiringDtos.PlacementCreate;
import com.amana.api.hiring.HiringDtos.PlacementEnd;
import com.amana.api.hiring.HiringDtos.PlacementEndResult;
import com.amana.api.hiring.HiringDtos.PlacementView;
import com.amana.api.hiring.HiringDtos.TrialComplete;
import com.amana.api.hiring.HiringDtos.TrialCreate;
import com.amana.api.hiring.HiringDtos.TrialView;
import com.amana.api.payroll.PayrollDtos.PayrollEntryView;
import com.amana.api.payroll.PayrollService;
import com.amana.api.placement.PlacementService;
import com.amana.api.worker.WorkerDtos.WorkerView;

import jakarta.validation.Valid;

/**
 * The employer's side of "How it works": tell us what you need, meet checked workers,
 * try a paid trial day, start work.
 */
@RestController
public class HiringController {

    private final HiringService hiring;
    private final PlacementService placements;
    private final PayrollService payroll;

    public HiringController(HiringService hiring, PlacementService placements, PayrollService payroll) {
        this.hiring = hiring;
        this.placements = placements;
        this.payroll = payroll;
    }

    // 1. Tell us what you need

    @PostMapping("/api/hire-requests")
    @ResponseStatus(HttpStatus.CREATED)
    public HireRequestView create(@Valid @RequestBody HireRequestCreate req) {
        return hiring.create(req);
    }

    @GetMapping("/api/hire-requests")
    public List<HireRequestView> mine() {
        return hiring.mine();
    }

    @GetMapping("/api/hire-requests/{id}")
    public HireRequestView get(@PathVariable Long id) {
        return hiring.get(id);
    }

    @PostMapping("/api/hire-requests/{id}/cancel")
    public HireRequestView cancel(@PathVariable Long id) {
        return hiring.cancel(id);
    }

    // 2. Meet checked workers

    @GetMapping("/api/hire-requests/{id}/matches")
    public List<WorkerView> matches(@PathVariable Long id) {
        return hiring.matches(id);
    }

    // 3. Try a paid trial day

    @PostMapping("/api/hire-requests/{id}/trials")
    @ResponseStatus(HttpStatus.CREATED)
    public TrialView scheduleTrial(@PathVariable Long id, @Valid @RequestBody TrialCreate req) {
        return hiring.scheduleTrial(id, req);
    }

    @GetMapping("/api/hire-requests/{id}/trials")
    public List<TrialView> trials(@PathVariable Long id) {
        return hiring.trials(id);
    }

    @PostMapping("/api/trials/{id}/complete")
    public TrialView completeTrial(@PathVariable Long id, @Valid @RequestBody TrialComplete req) {
        return hiring.completeTrial(id, req);
    }

    @PostMapping("/api/trials/{id}/cancel")
    public TrialView cancelTrial(@PathVariable Long id) {
        return hiring.cancelTrial(id);
    }

    // 4. Start work

    @PostMapping("/api/hire-requests/{id}/placements")
    @ResponseStatus(HttpStatus.CREATED)
    public PlacementView hire(@PathVariable Long id, @Valid @RequestBody PlacementCreate req) {
        return placements.hire(id, req);
    }

    @GetMapping("/api/placements")
    public List<PlacementView> myPlacements() {
        return placements.mine();
    }

    @GetMapping("/api/placements/{id}")
    public PlacementView placement(@PathVariable Long id) {
        return placements.get(id);
    }

    @PostMapping("/api/placements/{id}/end")
    public PlacementEndResult end(@PathVariable Long id, @Valid @RequestBody PlacementEnd req) {
        return placements.end(id, req);
    }

    @GetMapping("/api/placements/{id}/payroll")
    public List<PayrollEntryView> payroll(@PathVariable Long id) {
        return payroll.forPlacement(id);
    }
}
