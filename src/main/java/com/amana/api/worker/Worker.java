package com.amana.api.worker;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import com.amana.api.common.BaseEntity;
import com.amana.api.common.Names;

import jakarta.persistence.CascadeType;
import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OneToMany;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity
@Table(name = "worker")
@Getter
@Setter
@NoArgsConstructor
public class Worker extends BaseEntity {

    @Column(name = "full_name", nullable = false)
    private String fullName;

    /** Private until an employer hires this worker. */
    @Column(nullable = false, unique = true)
    private String phone;

    @Enumerated(EnumType.STRING)
    @Column(name = "job_type", nullable = false)
    private JobType jobType;

    /** Neighbourhood, such as "Lekki". */
    @Column(nullable = false)
    private String area;

    @Column(nullable = false)
    private String city = "Lagos";

    @Column(name = "years_experience", nullable = false)
    private int yearsExperience;

    @ElementCollection(fetch = FetchType.LAZY)
    @CollectionTable(name = "worker_language", joinColumns = @JoinColumn(name = "worker_id"))
    @Enumerated(EnumType.STRING)
    @Column(name = "language", nullable = false)
    private Set<SpokenLanguage> languages = new LinkedHashSet<>();

    /** The language Amana uses with this worker on WhatsApp. */
    @Enumerated(EnumType.STRING)
    @Column(name = "preferred_language", nullable = false)
    private SpokenLanguage preferredLanguage = SpokenLanguage.ENGLISH;

    /** Expected monthly salary in naira. Zero until an admin sets it. */
    @Column(name = "monthly_rate", nullable = false)
    private long monthlyRate;

    @Column(length = 2000)
    private String bio;

    /** The voice note the worker sent to join, stored by the WhatsApp integration. */
    @Column(name = "voice_note_url")
    private String voiceNoteUrl;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private WorkerStatus status = WorkerStatus.APPLIED;

    /** Average of approved reviews, null when there are none. Kept up to date by ReviewService. */
    @Column(name = "rating_average")
    private Double ratingAverage;

    /** Number of approved reviews. */
    @Column(name = "rating_count", nullable = false)
    private int ratingCount;

    @OneToMany(mappedBy = "worker", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<VerificationCheck> checks = new ArrayList<>();

    public Optional<VerificationCheck> check(CheckType type) {
        return checks.stream().filter(c -> c.getType() == type).findFirst();
    }

    public VerificationCheck checkOrCreate(CheckType type) {
        return check(type).orElseGet(() -> {
            VerificationCheck c = new VerificationCheck(this, type);
            checks.add(c);
            return c;
        });
    }

    public Set<CheckType> passedChecks() {
        Set<CheckType> passed = EnumSet.noneOf(CheckType.class);
        checks.stream().filter(VerificationCheck::passed).forEach(c -> passed.add(c.getType()));
        return passed;
    }

    /** Identity, guarantor and address must all have passed before anyone is listed. */
    public boolean meetsListingChecks() {
        Set<CheckType> passed = passedChecks();
        for (CheckType t : CheckType.values()) {
            if (t.requiredForListing() && !passed.contains(t)) {
                return false;
            }
        }
        return true;
    }

    /** "Emeka Okafor" becomes "Emeka O.": the full name stays private until hire. */
    public String displayName() {
        return Names.shortName(fullName);
    }
}
