package com.amana.api.meta;

import java.util.Arrays;
import java.util.List;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.amana.api.pricing.Plan;
import com.amana.api.pricing.PricingService;
import com.amana.api.pricing.PricingService.Quote;
import com.amana.api.worker.CheckType;
import com.amana.api.worker.JobType;
import com.amana.api.worker.SpokenLanguage;

/** Public reference data, so the frontend does not hard-code lists or prices. */
@RestController
@RequestMapping("/api/meta")
public class MetaController {

    public record Option(String value, String label) {}

    public record PlanOption(Plan value, String title, String description) {}

    public record CheckOption(CheckType value, String badge, String label, boolean requiredForListing) {}

    private final PricingService pricing;

    public MetaController(PricingService pricing) {
        this.pricing = pricing;
    }

    @GetMapping("/job-types")
    public List<Option> jobTypes() {
        return Arrays.stream(JobType.values()).map(j -> new Option(j.name(), j.label())).toList();
    }

    @GetMapping("/languages")
    public List<Option> languages() {
        return Arrays.stream(SpokenLanguage.values()).map(l -> new Option(l.name(), l.label())).toList();
    }

    @GetMapping("/plans")
    public List<PlanOption> plans() {
        return Arrays.stream(Plan.values()).map(p -> new PlanOption(p, p.title(), p.description())).toList();
    }

    @GetMapping("/checks")
    public List<CheckOption> checks() {
        return Arrays.stream(CheckType.values())
                .map(c -> new CheckOption(c, c.badge(), c.label(), c.requiredForListing())).toList();
    }

    /** What a plan costs for a given monthly salary. */
    @GetMapping("/quote")
    public Quote quote(@RequestParam Plan plan, @RequestParam long monthlySalary) {
        return pricing.quote(plan, Math.max(0, monthlySalary));
    }
}
