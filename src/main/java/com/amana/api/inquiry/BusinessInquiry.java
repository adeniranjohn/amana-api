package com.amana.api.inquiry;

import com.amana.api.common.BaseEntity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/** "Need a team, not one worker? Talk to us." */
@Entity
@Table(name = "business_inquiry")
@Getter
@Setter
@NoArgsConstructor
public class BusinessInquiry extends BaseEntity {

    public enum OrganisationType { HOME, SHOP, ESTATE, COMPANY }

    public enum Status { NEW, CONTACTED, CLOSED }

    @Column(name = "contact_name", nullable = false)
    private String contactName;

    @Column(name = "organisation_name")
    private String organisationName;

    @Enumerated(EnumType.STRING)
    @Column(name = "organisation_type", nullable = false)
    private OrganisationType organisationType;

    @Column(nullable = false)
    private String phone;

    private String email;

    /** Roughly how many workers they need. */
    @Column(name = "workers_needed")
    private Integer workersNeeded;

    @Column(length = 2000)
    private String message;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private Status status = Status.NEW;
}
