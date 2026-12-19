package com.amana.api.payroll;

import java.time.LocalDate;

import com.amana.api.common.BaseEntity;
import com.amana.api.placement.Placement;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/** One month of pay for a worker Amana employs: salary, pension, health cover and the employer's bill. */
@Entity
@Table(name = "payroll_entry")
@Getter
@Setter
@NoArgsConstructor
public class PayrollEntry extends BaseEntity {

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "placement_id")
    private Placement placement;

    /** The month, as "2026-12". */
    @Column(nullable = false, length = 7)
    private String period;

    @Column(name = "gross_salary", nullable = false)
    private long grossSalary;

    @Column(name = "employee_pension", nullable = false)
    private long employeePension;

    @Column(name = "employer_pension", nullable = false)
    private long employerPension;

    @Column(name = "health_cover", nullable = false)
    private long healthCover;

    @Column(name = "service_fee", nullable = false)
    private long serviceFee;

    @Column(name = "worker_net_pay", nullable = false)
    private long workerNetPay;

    @Column(name = "employer_total", nullable = false)
    private long employerTotal;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private PayrollStatus status = PayrollStatus.DUE;

    @Column(name = "paid_on")
    private LocalDate paidOn;
}
