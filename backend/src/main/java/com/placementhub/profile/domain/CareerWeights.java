package com.placementhub.profile.domain;

import com.placementhub.catalog.domain.CompanyCategory;
import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import java.time.Instant;
import java.util.Collection;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

/**
 * How much the student cares about each {@link CareerFactor}. One column per factor (not a
 * key/value table) so the database can enforce the 0–10 range and "not all zero" rules.
 */
@Entity
@Table(name = "career_preferences")
public class CareerWeights {

    @Id
    @Column(name = "user_id")
    private Long userId;

    @Column(name = "w_salary", nullable = false)
    private byte salary;
    @Column(name = "w_career_growth", nullable = false)
    private byte careerGrowth;
    @Column(name = "w_learning", nullable = false)
    private byte learning;
    @Column(name = "w_work_life_balance", nullable = false)
    private byte workLifeBalance;
    @Column(name = "w_job_security", nullable = false)
    private byte jobSecurity;
    @Column(name = "w_company_type", nullable = false)
    private byte companyType;
    @Column(name = "w_job_role", nullable = false)
    private byte jobRole;
    @Column(name = "w_location", nullable = false)
    private byte location;
    @Column(name = "w_tech_stack", nullable = false)
    private byte techStack;
    @Column(name = "w_employment_conditions", nullable = false)
    private byte employmentConditions;

    @ElementCollection
    @Enumerated(EnumType.STRING)
    @CollectionTable(name = "career_preferred_company_types", joinColumns = @JoinColumn(name = "user_id"))
    @Column(name = "company_type", length = 16, nullable = false)
    private Set<CompanyCategory> preferredCompanyTypes = new LinkedHashSet<>();

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @Version
    private Integer version;

    protected CareerWeights() {
    }

    public static CareerWeights newFor(Long userId) {
        CareerWeights weights = new CareerWeights();
        weights.userId = userId;
        return weights;
    }

    public boolean isNew() {
        return version == null;
    }

    /** @param weights a value for every factor, already range-checked */
    public void update(Map<CareerFactor, Integer> weights, Collection<CompanyCategory> companyTypes) {
        salary = weight(weights, CareerFactor.SALARY);
        careerGrowth = weight(weights, CareerFactor.CAREER_GROWTH);
        learning = weight(weights, CareerFactor.LEARNING);
        workLifeBalance = weight(weights, CareerFactor.WORK_LIFE_BALANCE);
        jobSecurity = weight(weights, CareerFactor.JOB_SECURITY);
        companyType = weight(weights, CareerFactor.COMPANY_TYPE);
        jobRole = weight(weights, CareerFactor.JOB_ROLE);
        location = weight(weights, CareerFactor.LOCATION);
        techStack = weight(weights, CareerFactor.TECH_STACK);
        employmentConditions = weight(weights, CareerFactor.EMPLOYMENT_CONDITIONS);
        preferredCompanyTypes.clear();
        preferredCompanyTypes.addAll(companyTypes);
    }

    public Map<CareerFactor, Integer> asMap() {
        Map<CareerFactor, Integer> map = new EnumMap<>(CareerFactor.class);
        map.put(CareerFactor.SALARY, (int) salary);
        map.put(CareerFactor.CAREER_GROWTH, (int) careerGrowth);
        map.put(CareerFactor.LEARNING, (int) learning);
        map.put(CareerFactor.WORK_LIFE_BALANCE, (int) workLifeBalance);
        map.put(CareerFactor.JOB_SECURITY, (int) jobSecurity);
        map.put(CareerFactor.COMPANY_TYPE, (int) companyType);
        map.put(CareerFactor.JOB_ROLE, (int) jobRole);
        map.put(CareerFactor.LOCATION, (int) location);
        map.put(CareerFactor.TECH_STACK, (int) techStack);
        map.put(CareerFactor.EMPLOYMENT_CONDITIONS, (int) employmentConditions);
        return map;
    }

    public Set<CompanyCategory> getPreferredCompanyTypes() {
        return preferredCompanyTypes.isEmpty()
                ? EnumSet.noneOf(CompanyCategory.class)
                : EnumSet.copyOf(preferredCompanyTypes);
    }

    public Integer getVersion() {
        return version;
    }

    private static byte weight(Map<CareerFactor, Integer> weights, CareerFactor factor) {
        Integer value = weights.get(factor);
        if (value == null || value < CareerFactor.MIN_WEIGHT || value > CareerFactor.MAX_WEIGHT) {
            throw new IllegalArgumentException("Invalid weight for " + factor + ": " + value);
        }
        return value.byteValue();
    }
}
