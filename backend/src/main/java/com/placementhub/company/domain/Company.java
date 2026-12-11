package com.placementhub.company.domain;

import com.placementhub.common.PublicIds;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

/**
 * A company, shared by all students (docs/DATABASE.md §1.1). For now it holds only the name
 * as written in emails; facts with sources (headquarters, size, overview) arrive in Phase 3.
 * Nothing about a company is ever invented.
 */
@Entity
@Table(name = "companies")
public class Company {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "public_id", nullable = false, length = 26, updatable = false, columnDefinition = "char(26)")
    private String publicId;

    @Column(nullable = false, length = 200)
    private String name;

    @Column(name = "normalized_name", nullable = false, length = 200, updatable = false)
    private String normalizedName;

    @Column(length = 500)
    private String website;

    @Column(name = "is_demo", nullable = false)
    private boolean demo;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected Company() {
    }

    public static Company named(String name, String normalizedName, String website, boolean demo) {
        Company company = new Company();
        company.publicId = PublicIds.newId();
        company.name = name;
        company.normalizedName = normalizedName;
        company.website = website;
        company.demo = demo;
        return company;
    }

    /** Fills a missing website from a later email; never overwrites one already known. */
    public void learnWebsite(String website) {
        if (this.website == null && website != null) {
            this.website = website;
        }
    }

    public Long getId() {
        return id;
    }

    public String getPublicId() {
        return publicId;
    }

    public String getName() {
        return name;
    }

    public String getWebsite() {
        return website;
    }

    public boolean isDemo() {
        return demo;
    }
}
