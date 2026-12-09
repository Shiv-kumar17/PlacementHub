-- V2: reference catalog (branches, skills) and the student profile aggregate.
-- Modules reference each other by id only (no cross-module JPA associations),
-- but the database still enforces integrity with foreign keys.

-- ---------------------------------------------------------------- catalog
CREATE TABLE branches (
    code        VARCHAR(16)  NOT NULL,
    name        VARCHAR(120) NOT NULL,
    sort_order  INT          NOT NULL DEFAULT 0,
    CONSTRAINT pk_branches PRIMARY KEY (code)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci;

CREATE TABLE skills (
    id               BIGINT      NOT NULL AUTO_INCREMENT,
    canonical_name   VARCHAR(80) NOT NULL,
    normalized_name  VARCHAR(80) NOT NULL,  -- lower-case, single-spaced; used for lookups
    category         VARCHAR(16) NOT NULL,
    CONSTRAINT pk_skills PRIMARY KEY (id),
    CONSTRAINT uq_skills_normalized_name UNIQUE (normalized_name),
    CONSTRAINT ck_skills_category CHECK (category IN ('LANGUAGE', 'FRAMEWORK', 'TOOL', 'CONCEPT', 'SOFT'))
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci;

-- Alternative spellings ("js" -> JavaScript, "cpp" -> C++). Also used by email extraction later.
CREATE TABLE skill_aliases (
    alias_normalized VARCHAR(80) NOT NULL,
    skill_id         BIGINT      NOT NULL,
    CONSTRAINT pk_skill_aliases PRIMARY KEY (alias_normalized),
    CONSTRAINT fk_skill_aliases_skill FOREIGN KEY (skill_id) REFERENCES skills (id) ON DELETE CASCADE
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci;

CREATE INDEX ix_skill_aliases_skill ON skill_aliases (skill_id);

-- ---------------------------------------------------------------- profile
CREATE TABLE student_profiles (
    user_id              BIGINT        NOT NULL,
    college_name         VARCHAR(150)  NOT NULL,
    degree               VARCHAR(16)   NOT NULL,
    branch_code          VARCHAR(16)   NOT NULL,
    specialization       VARCHAR(120)  NULL,
    graduation_year      SMALLINT      NOT NULL,
    current_semester     TINYINT       NOT NULL,
    cgpa                 DECIMAL(4, 2) NOT NULL,
    class10_percentage   DECIMAL(5, 2) NOT NULL,
    class12_percentage   DECIMAL(5, 2) NULL,      -- NULL for diploma lateral entry
    diploma_percentage   DECIMAL(5, 2) NULL,
    active_backlogs      SMALLINT      NOT NULL DEFAULT 0,
    historical_backlogs  SMALLINT      NOT NULL DEFAULT 0,  -- all backlogs ever, including active
    timezone             VARCHAR(40)   NOT NULL DEFAULT 'Asia/Kolkata',
    created_at           DATETIME(6)   NOT NULL,
    updated_at           DATETIME(6)   NOT NULL,
    version              INT           NOT NULL DEFAULT 0,
    CONSTRAINT pk_student_profiles PRIMARY KEY (user_id),
    CONSTRAINT fk_student_profiles_user FOREIGN KEY (user_id) REFERENCES users (id) ON DELETE CASCADE,
    CONSTRAINT fk_student_profiles_branch FOREIGN KEY (branch_code) REFERENCES branches (code),
    CONSTRAINT ck_student_profiles_cgpa CHECK (cgpa BETWEEN 0 AND 10),
    CONSTRAINT ck_student_profiles_class10 CHECK (class10_percentage BETWEEN 0 AND 100),
    CONSTRAINT ck_student_profiles_class12 CHECK (class12_percentage IS NULL OR class12_percentage BETWEEN 0 AND 100),
    CONSTRAINT ck_student_profiles_diploma CHECK (diploma_percentage IS NULL OR diploma_percentage BETWEEN 0 AND 100),
    CONSTRAINT ck_student_profiles_backlogs CHECK (active_backlogs >= 0 AND historical_backlogs >= active_backlogs),
    CONSTRAINT ck_student_profiles_semester CHECK (current_semester BETWEEN 1 AND 12)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci;

CREATE INDEX ix_student_profiles_grad_branch ON student_profiles (graduation_year, branch_code);

CREATE TABLE student_skills (
    user_id      BIGINT      NOT NULL,
    skill_id     BIGINT      NOT NULL,
    proficiency  TINYINT     NOT NULL,
    source       VARCHAR(16) NOT NULL,
    created_at   DATETIME(6) NOT NULL,
    CONSTRAINT pk_student_skills PRIMARY KEY (user_id, skill_id),
    CONSTRAINT fk_student_skills_user FOREIGN KEY (user_id) REFERENCES users (id) ON DELETE CASCADE,
    CONSTRAINT fk_student_skills_skill FOREIGN KEY (skill_id) REFERENCES skills (id),
    CONSTRAINT ck_student_skills_proficiency CHECK (proficiency BETWEEN 1 AND 5),
    CONSTRAINT ck_student_skills_source CHECK (source IN ('MANUAL', 'RESUME'))
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci;

CREATE INDEX ix_student_skills_skill ON student_skills (skill_id);

CREATE TABLE student_certifications (
    id              BIGINT       NOT NULL AUTO_INCREMENT,
    user_id         BIGINT       NOT NULL,
    name            VARCHAR(150) NOT NULL,
    issuer          VARCHAR(120) NULL,
    issued_on       DATE         NULL,
    credential_url  VARCHAR(500) NULL,
    created_at      DATETIME(6)  NOT NULL,
    CONSTRAINT pk_student_certifications PRIMARY KEY (id),
    CONSTRAINT fk_student_certifications_user FOREIGN KEY (user_id) REFERENCES users (id) ON DELETE CASCADE
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci;

CREATE INDEX ix_student_certifications_user ON student_certifications (user_id);

-- ------------------------------------------------------------ preferences
CREATE TABLE student_preferences (
    user_id             BIGINT      NOT NULL,
    expected_ctc_paise  BIGINT      NULL,
    career_goals        TEXT        NULL,
    created_at          DATETIME(6) NOT NULL,
    updated_at          DATETIME(6) NOT NULL,
    version             INT         NOT NULL DEFAULT 0,
    CONSTRAINT pk_student_preferences PRIMARY KEY (user_id),
    CONSTRAINT fk_student_preferences_user FOREIGN KEY (user_id) REFERENCES users (id) ON DELETE CASCADE,
    CONSTRAINT ck_student_preferences_ctc CHECK (expected_ctc_paise IS NULL OR expected_ctc_paise >= 0)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci;

CREATE TABLE student_preferred_roles (
    user_id  BIGINT      NOT NULL,
    role     VARCHAR(80) NOT NULL,
    CONSTRAINT pk_student_preferred_roles PRIMARY KEY (user_id, role),
    CONSTRAINT fk_student_preferred_roles_prefs FOREIGN KEY (user_id)
        REFERENCES student_preferences (user_id) ON DELETE CASCADE
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci;

CREATE TABLE student_preferred_locations (
    user_id   BIGINT      NOT NULL,
    location  VARCHAR(80) NOT NULL,
    CONSTRAINT pk_student_preferred_locations PRIMARY KEY (user_id, location),
    CONSTRAINT fk_student_preferred_locations_prefs FOREIGN KEY (user_id)
        REFERENCES student_preferences (user_id) ON DELETE CASCADE
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci;

-- Weights for the Career Fit Score (PRD FR-9). 0 = ignore this factor, 10 = most important.
CREATE TABLE career_preferences (
    user_id                  BIGINT      NOT NULL,
    w_salary                 TINYINT     NOT NULL,
    w_career_growth          TINYINT     NOT NULL,
    w_learning               TINYINT     NOT NULL,
    w_work_life_balance      TINYINT     NOT NULL,
    w_job_security           TINYINT     NOT NULL,
    w_company_type           TINYINT     NOT NULL,
    w_job_role               TINYINT     NOT NULL,
    w_location               TINYINT     NOT NULL,
    w_tech_stack             TINYINT     NOT NULL,
    w_employment_conditions  TINYINT     NOT NULL,
    created_at               DATETIME(6) NOT NULL,
    updated_at               DATETIME(6) NOT NULL,
    version                  INT         NOT NULL DEFAULT 0,
    CONSTRAINT pk_career_preferences PRIMARY KEY (user_id),
    CONSTRAINT fk_career_preferences_user FOREIGN KEY (user_id) REFERENCES users (id) ON DELETE CASCADE,
    CONSTRAINT ck_career_preferences_range CHECK (
        w_salary BETWEEN 0 AND 10 AND w_career_growth BETWEEN 0 AND 10 AND w_learning BETWEEN 0 AND 10
        AND w_work_life_balance BETWEEN 0 AND 10 AND w_job_security BETWEEN 0 AND 10
        AND w_company_type BETWEEN 0 AND 10 AND w_job_role BETWEEN 0 AND 10 AND w_location BETWEEN 0 AND 10
        AND w_tech_stack BETWEEN 0 AND 10 AND w_employment_conditions BETWEEN 0 AND 10),
    CONSTRAINT ck_career_preferences_nonzero CHECK (
        w_salary + w_career_growth + w_learning + w_work_life_balance + w_job_security + w_company_type
        + w_job_role + w_location + w_tech_stack + w_employment_conditions > 0)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci;

CREATE TABLE career_preferred_company_types (
    user_id       BIGINT      NOT NULL,
    company_type  VARCHAR(16) NOT NULL,
    CONSTRAINT pk_career_preferred_company_types PRIMARY KEY (user_id, company_type),
    CONSTRAINT fk_career_preferred_company_types_prefs FOREIGN KEY (user_id)
        REFERENCES career_preferences (user_id) ON DELETE CASCADE,
    CONSTRAINT ck_career_preferred_company_types CHECK
        (company_type IN ('PRODUCT', 'SERVICE', 'STARTUP', 'MNC', 'GCC', 'CONSULTING'))
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci;
