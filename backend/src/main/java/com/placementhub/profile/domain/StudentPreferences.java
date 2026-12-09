package com.placementhub.profile.domain;

import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import java.time.Instant;
import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.Set;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

/** Job preferences: roles, locations, expected CTC and free-text career goals. */
@Entity
@Table(name = "student_preferences")
public class StudentPreferences {

    @Id
    @Column(name = "user_id")
    private Long userId;

    @Column(name = "expected_ctc_paise")
    private Long expectedCtcPaise;

    @Column(name = "career_goals", columnDefinition = "text")
    private String careerGoals;

    @ElementCollection
    @CollectionTable(name = "student_preferred_roles", joinColumns = @JoinColumn(name = "user_id"))
    @Column(name = "role", length = 80, nullable = false)
    private Set<String> preferredRoles = new LinkedHashSet<>();

    @ElementCollection
    @CollectionTable(name = "student_preferred_locations", joinColumns = @JoinColumn(name = "user_id"))
    @Column(name = "location", length = 80, nullable = false)
    private Set<String> preferredLocations = new LinkedHashSet<>();

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @Version
    private Integer version;

    protected StudentPreferences() {
    }

    public static StudentPreferences newFor(Long userId) {
        StudentPreferences preferences = new StudentPreferences();
        preferences.userId = userId;
        return preferences;
    }

    public boolean isNew() {
        return version == null;
    }

    public void update(Collection<String> roles, Collection<String> locations, Long expectedCtcPaise, String careerGoals) {
        preferredRoles.clear();
        preferredRoles.addAll(roles);
        preferredLocations.clear();
        preferredLocations.addAll(locations);
        this.expectedCtcPaise = expectedCtcPaise;
        this.careerGoals = careerGoals;
    }

    public Set<String> getPreferredRoles() {
        return Set.copyOf(preferredRoles);
    }

    public Set<String> getPreferredLocations() {
        return Set.copyOf(preferredLocations);
    }

    public Long getExpectedCtcPaise() {
        return expectedCtcPaise;
    }

    public String getCareerGoals() {
        return careerGoals;
    }

    public Integer getVersion() {
        return version;
    }
}
