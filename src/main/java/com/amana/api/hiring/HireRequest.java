package com.amana.api.hiring;

import java.time.Instant;

import com.amana.api.common.BaseEntity;
import com.amana.api.placement.Placement;
import com.amana.api.pricing.Plan;
import com.amana.api.user.User;
import com.amana.api.worker.JobType;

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

/** "Tell us what you need": the job, the area and the days, typed or as a voice note. */
@Entity
@Table(name = "hire_request")
@Getter
@Setter
@NoArgsConstructor
public class HireRequest extends BaseEntity {

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "employer_id")
    private User employer;

    @Enumerated(EnumType.STRING)
    @Column(name = "job_type", nullable = false)
    private JobType jobType;

    @Column(nullable = false)
    private String area;

    /** Free text, such as "Mon to Sat, live-out". */
    @Column(nullable = false)
    private String schedule;

    @Column(length = 2000)
    private String details;

    @Column(name = "voice_note_url")
    private String voiceNoteUrl;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private Plan plan;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private HireRequestStatus status = HireRequestStatus.OPEN;

    /** Set when this request was reopened to replace a worker who left. */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "replacing_placement_id")
    private Placement replacingPlacement;

    /** The next hire on this request carries no fee. */
    @Column(name = "free_replacement", nullable = false)
    private boolean freeReplacement;

    @Enumerated(EnumType.STRING)
    @Column(name = "contact_preference", nullable = false)
    private ContactPreference contactPreference = ContactPreference.EMAIL;

    /** When an operator or manager last contacted the employer about this request; null until then. */
    @Column(name = "followed_up_at")
    private Instant followedUpAt;

    @Column(name = "followed_up_by")
    private String followedUpBy;

    @Column(name = "follow_up_note", length = 2000)
    private String followUpNote;
}
