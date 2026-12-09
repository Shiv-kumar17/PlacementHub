package com.placementhub.profile.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.IdClass;
import jakarta.persistence.PostLoad;
import jakarta.persistence.PostPersist;
import jakarta.persistence.Table;
import jakarta.persistence.Transient;
import java.io.Serializable;
import java.time.Instant;
import org.hibernate.annotations.CreationTimestamp;
import org.springframework.data.domain.Persistable;

/**
 * One skill a student has, with a self-rated proficiency (1–5). The skill itself lives in
 * the catalog module and is referenced by id only.
 *
 * <p>Implements {@link Persistable} because the composite key is assigned by us: without it,
 * Spring Data would see a non-null id, assume the row exists and issue a needless SELECT
 * (merge) before every insert.
 */
@Entity
@Table(name = "student_skills")
@IdClass(StudentSkill.Key.class)
public class StudentSkill implements Persistable<StudentSkill.Key> {

    @Id
    @Column(name = "user_id")
    private Long userId;

    @Id
    @Column(name = "skill_id")
    private Long skillId;

    @Column(nullable = false)
    private byte proficiency;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 16)
    private SkillSource source;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Transient
    private boolean isNew = true;

    protected StudentSkill() {
    }

    public StudentSkill(Long userId, Long skillId, int proficiency, SkillSource source) {
        this.userId = userId;
        this.skillId = skillId;
        this.proficiency = (byte) proficiency;
        this.source = source;
    }

    @PostLoad
    @PostPersist
    void markNotNew() {
        this.isNew = false;
    }

    @Override
    public Key getId() {
        return new Key(userId, skillId);
    }

    @Override
    public boolean isNew() {
        return isNew;
    }

    public Long getUserId() {
        return userId;
    }

    public Long getSkillId() {
        return skillId;
    }

    public int getProficiency() {
        return proficiency;
    }

    public SkillSource getSource() {
        return source;
    }

    /** Composite primary key (user_id, skill_id). */
    public record Key(Long userId, Long skillId) implements Serializable {
    }
}
