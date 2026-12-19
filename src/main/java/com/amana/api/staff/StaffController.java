package com.amana.api.staff;

import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.amana.api.staff.StaffDtos.OperatorCreate;
import com.amana.api.staff.StaffDtos.OperatorCreated;
import com.amana.api.staff.StaffDtos.StaffView;

import jakarta.validation.Valid;

/** Platform managers only (see SecurityConfig): who works in operations, and adding operators. */
@RestController
@RequestMapping("/api/admin/staff")
public class StaffController {

    private final StaffService staff;

    public StaffController(StaffService staff) {
        this.staff = staff;
    }

    @GetMapping
    public List<StaffView> list() {
        return staff.list();
    }

    @PostMapping("/operators")
    @ResponseStatus(HttpStatus.CREATED)
    public OperatorCreated addOperator(@Valid @RequestBody OperatorCreate req) {
        return staff.addOperator(req);
    }

    @PostMapping("/{id}/deactivate")
    public StaffView deactivate(@PathVariable Long id) {
        return staff.setActive(id, false);
    }

    @PostMapping("/{id}/activate")
    public StaffView activate(@PathVariable Long id) {
        return staff.setActive(id, true);
    }
}
