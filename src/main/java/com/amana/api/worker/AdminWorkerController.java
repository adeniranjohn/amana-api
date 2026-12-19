package com.amana.api.worker;

import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.amana.api.common.PageResponse;
import com.amana.api.worker.WorkerDtos.AdminWorkerView;
import com.amana.api.worker.WorkerDtos.CheckUpdateRequest;
import com.amana.api.worker.WorkerDtos.WorkerCreateRequest;
import com.amana.api.worker.WorkerDtos.WorkerUpdateRequest;

import jakarta.validation.Valid;

/** Operators and managers: registering workers, profiles, checks, listing. */
@RestController
@RequestMapping("/api/admin/workers")
public class AdminWorkerController {

    private final WorkerService workers;

    public AdminWorkerController(WorkerService workers) {
        this.workers = workers;
    }

    @GetMapping
    public PageResponse<AdminWorkerView> list(
            @RequestParam(required = false) WorkerStatus status,
            @PageableDefault(size = 50, sort = "createdAt", direction = Sort.Direction.DESC) Pageable pageable) {
        return workers.adminList(status, pageable);
    }

    /** Register a worker an operator has spoken to. */
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public AdminWorkerView create(@Valid @RequestBody WorkerCreateRequest req) {
        return workers.create(req);
    }

    @GetMapping("/{id}")
    public AdminWorkerView get(@PathVariable Long id) {
        return workers.adminGet(id);
    }

    @PutMapping("/{id}")
    public AdminWorkerView update(@PathVariable Long id, @Valid @RequestBody WorkerUpdateRequest req) {
        return workers.update(id, req);
    }

    @PutMapping("/{id}/checks/{type}")
    public AdminWorkerView updateCheck(@PathVariable Long id, @PathVariable CheckType type,
                                       @Valid @RequestBody CheckUpdateRequest req,
                                       @AuthenticationPrincipal Jwt admin) {
        return workers.updateCheck(id, type, req, admin.getClaimAsString("name"));
    }

    @PostMapping("/{id}/list")
    public AdminWorkerView listWorker(@PathVariable Long id) {
        return workers.list(id);
    }

    @PostMapping("/{id}/deactivate")
    public AdminWorkerView deactivate(@PathVariable Long id) {
        return workers.deactivate(id);
    }
}
