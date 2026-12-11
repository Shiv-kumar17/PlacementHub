-- V3: email ingestion, AI extraction audit trail, companies, opportunities and eligibility.
-- Phase 2, slice 1 (paste -> extract -> opportunity -> eligibility). Gmail connections,
-- attachments, rounds and student corrections arrive in later migrations.
-- Opportunities and emails are per user (private inbox data); companies are global (public names only).

-- ------------------------------------------------------------ email processing
CREATE TABLE source_emails (
    id                         BIGINT        NOT NULL AUTO_INCREMENT,
    public_id                  CHAR(26)      NOT NULL,
    user_id                    BIGINT        NOT NULL,
    gmail_message_id           VARCHAR(64)   NULL,      -- set for Gmail-synced mail (later)
    gmail_thread_id            VARCHAR(64)   NULL,
    origin                     VARCHAR(16)   NOT NULL,  -- GMAIL / UPLOAD / PASTE / SYNTHETIC
    sender                     VARCHAR(320)  NULL,
    subject                    VARCHAR(500)  NULL,
    received_at                DATETIME(6)   NOT NULL,
    content_hash               CHAR(64)      NOT NULL,  -- SHA-256 of the normalized text, for duplicates
    body_text                  MEDIUMTEXT    NULL,      -- normalized plain text, never raw HTML
    classification             VARCHAR(32)   NULL,
    processing_status          VARCHAR(24)   NOT NULL,  -- SKIPPED / PENDING_EXTRACTION / EXTRACTED / FAILED / NEEDS_REVIEW
    status_detail              VARCHAR(300)  NULL,      -- short, user-facing; never email content
    created_at                 DATETIME(6)   NOT NULL,
    updated_at                 DATETIME(6)   NOT NULL,
    CONSTRAINT pk_source_emails PRIMARY KEY (id),
    CONSTRAINT uq_source_emails_public_id UNIQUE (public_id),
    CONSTRAINT uq_source_emails_gmail_message UNIQUE (user_id, gmail_message_id),
    CONSTRAINT fk_source_emails_user FOREIGN KEY (user_id) REFERENCES users (id) ON DELETE CASCADE,
    CONSTRAINT ck_source_emails_origin CHECK (origin IN ('GMAIL', 'UPLOAD', 'PASTE', 'SYNTHETIC'))
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci;

CREATE INDEX ix_source_emails_user_hash ON source_emails (user_id, content_hash);
CREATE INDEX ix_source_emails_user_received ON source_emails (user_id, received_at);
CREATE INDEX ix_source_emails_status ON source_emails (processing_status);

-- One row per AI/rules run over an email: provider, versions, timing, raw output and the
-- validator's findings. Lets us explain (and later re-run) every extracted value.
CREATE TABLE extraction_runs (
    id                 BIGINT       NOT NULL AUTO_INCREMENT,
    source_email_id    BIGINT       NOT NULL,
    provider           VARCHAR(16)  NOT NULL,   -- MOCK / GEMINI
    model              VARCHAR(80)  NULL,
    prompt_version     VARCHAR(32)  NOT NULL,
    schema_version     VARCHAR(16)  NOT NULL,
    status             VARCHAR(16)  NOT NULL,   -- SUCCESS / FAILED
    classification     VARCHAR(32)  NULL,
    latency_ms         INT          NOT NULL,
    raw_output         JSON         NULL,       -- provider output before validation (retention: 30 days, later job)
    validation_issues  JSON         NULL,
    created_at         DATETIME(6)  NOT NULL,
    CONSTRAINT pk_extraction_runs PRIMARY KEY (id),
    CONSTRAINT fk_extraction_runs_email FOREIGN KEY (source_email_id) REFERENCES source_emails (id) ON DELETE CASCADE
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci;

CREATE INDEX ix_extraction_runs_email ON extraction_runs (source_email_id);

-- ------------------------------------------------------------ companies (global)
CREATE TABLE companies (
    id               BIGINT        NOT NULL AUTO_INCREMENT,
    public_id        CHAR(26)      NOT NULL,
    name             VARCHAR(200)  NOT NULL,
    normalized_name  VARCHAR(200)  NOT NULL,   -- lower-case, no punctuation or legal suffix ("pvt ltd")
    website          VARCHAR(500)  NULL,
    is_demo          BOOLEAN       NOT NULL DEFAULT FALSE,
    created_at       DATETIME(6)   NOT NULL,
    updated_at       DATETIME(6)   NOT NULL,
    CONSTRAINT pk_companies PRIMARY KEY (id),
    CONSTRAINT uq_companies_public_id UNIQUE (public_id),
    CONSTRAINT uq_companies_normalized_name UNIQUE (normalized_name)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci;

-- ------------------------------------------------------------ opportunities (per user)
CREATE TABLE opportunities (
    id                              BIGINT         NOT NULL AUTO_INCREMENT,
    public_id                       CHAR(26)       NOT NULL,
    user_id                         BIGINT         NOT NULL,
    company_id                      BIGINT         NOT NULL,
    title                           VARCHAR(200)   NULL,       -- NULL when the email does not name the role
    normalized_role                 VARCHAR(200)   NOT NULL DEFAULT '',
    employment_type                 VARCHAR(16)    NULL,       -- FULL_TIME / INTERNSHIP / INTERN_PPO
    ctc_paise                       BIGINT         NULL,
    stipend_monthly_paise           BIGINT         NULL,
    currency                        CHAR(3)        NOT NULL DEFAULT 'INR',
    compensation_raw                VARCHAR(300)   NULL,       -- the text the amount came from
    registration_deadline           DATETIME(6)    NULL,       -- UTC
    deadline_time_stated            BOOLEAN        NOT NULL DEFAULT FALSE,
    deadline_timezone_stated        BOOLEAN        NOT NULL DEFAULT FALSE,
    registration_url                VARCHAR(2000)  NULL,       -- shown, never fetched by the server
    bond_details                    VARCHAR(500)   NULL,
    status                          VARCHAR(16)    NOT NULL DEFAULT 'OPEN',
    drive_window_key                CHAR(7)        NOT NULL,   -- 'yyyy-MM' of the drive; part of the duplicate key
    is_demo                         BOOLEAN        NOT NULL DEFAULT FALSE,
    created_at                      DATETIME(6)    NOT NULL,
    updated_at                      DATETIME(6)    NOT NULL,
    version                         INT            NOT NULL DEFAULT 0,
    CONSTRAINT pk_opportunities PRIMARY KEY (id),
    CONSTRAINT uq_opportunities_public_id UNIQUE (public_id),
    CONSTRAINT uq_opportunities_dedupe UNIQUE (user_id, company_id, normalized_role, drive_window_key),
    CONSTRAINT fk_opportunities_user FOREIGN KEY (user_id) REFERENCES users (id) ON DELETE CASCADE,
    CONSTRAINT fk_opportunities_company FOREIGN KEY (company_id) REFERENCES companies (id),
    CONSTRAINT ck_opportunities_money CHECK ((ctc_paise IS NULL OR ctc_paise > 0)
        AND (stipend_monthly_paise IS NULL OR stipend_monthly_paise > 0))
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci;

CREATE INDEX ix_opportunities_user_status_deadline ON opportunities (user_id, status, registration_deadline);

-- Scalar eligibility rules (1:1). NULL means "the email does not say".
CREATE TABLE opportunity_requirements (
    opportunity_id           BIGINT         NOT NULL,
    min_cgpa                 DECIMAL(4, 2)  NULL,
    min_class10_pct          DECIMAL(5, 2)  NULL,
    min_class12_pct          DECIMAL(5, 2)  NULL,
    max_active_backlogs      SMALLINT       NULL,
    max_historical_backlogs  SMALLINT       NULL,
    all_branches             BOOLEAN        NOT NULL DEFAULT FALSE,
    extra_conditions         TEXT           NULL,
    CONSTRAINT pk_opportunity_requirements PRIMARY KEY (opportunity_id),
    CONSTRAINT fk_opportunity_requirements_opp FOREIGN KEY (opportunity_id) REFERENCES opportunities (id) ON DELETE CASCADE,
    CONSTRAINT ck_opportunity_requirements_ranges CHECK ((min_cgpa IS NULL OR min_cgpa BETWEEN 0 AND 10)
        AND (min_class10_pct IS NULL OR min_class10_pct BETWEEN 0 AND 100)
        AND (min_class12_pct IS NULL OR min_class12_pct BETWEEN 0 AND 100)
        AND (max_active_backlogs IS NULL OR max_active_backlogs >= 0)
        AND (max_historical_backlogs IS NULL OR max_historical_backlogs >= 0))
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci;

CREATE TABLE opportunity_eligible_branches (
    opportunity_id  BIGINT       NOT NULL,
    branch_code     VARCHAR(16)  NOT NULL,
    CONSTRAINT pk_opportunity_eligible_branches PRIMARY KEY (opportunity_id, branch_code),
    CONSTRAINT fk_oeb_opportunity FOREIGN KEY (opportunity_id) REFERENCES opportunities (id) ON DELETE CASCADE,
    CONSTRAINT fk_oeb_branch FOREIGN KEY (branch_code) REFERENCES branches (code)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci;

-- Branch names from the email that did not map to a known branch ("Instrumentation & Control").
-- Kept so eligibility can say UNKNOWN instead of a wrong NOT_ELIGIBLE.
CREATE TABLE opportunity_unmatched_branches (
    opportunity_id  BIGINT        NOT NULL,
    raw_name        VARCHAR(120)  NOT NULL,
    CONSTRAINT pk_opportunity_unmatched_branches PRIMARY KEY (opportunity_id, raw_name),
    CONSTRAINT fk_oub_opportunity FOREIGN KEY (opportunity_id) REFERENCES opportunities (id) ON DELETE CASCADE
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci;

CREATE TABLE opportunity_grad_years (
    opportunity_id  BIGINT    NOT NULL,
    grad_year       SMALLINT  NOT NULL,
    CONSTRAINT pk_opportunity_grad_years PRIMARY KEY (opportunity_id, grad_year),
    CONSTRAINT fk_ogy_opportunity FOREIGN KEY (opportunity_id) REFERENCES opportunities (id) ON DELETE CASCADE
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci;

-- Skills named in the email. skill_id is NULL when the name is not in the skills dictionary;
-- the raw name is kept either way.
CREATE TABLE opportunity_skills (
    id              BIGINT       NOT NULL AUTO_INCREMENT,
    opportunity_id  BIGINT       NOT NULL,
    skill_id        BIGINT       NULL,
    raw_name        VARCHAR(80)  NOT NULL,
    requirement     VARCHAR(16)  NOT NULL,   -- MANDATORY / PREFERRED
    CONSTRAINT pk_opportunity_skills PRIMARY KEY (id),
    CONSTRAINT uq_opportunity_skills UNIQUE (opportunity_id, raw_name),
    CONSTRAINT fk_os_opportunity FOREIGN KEY (opportunity_id) REFERENCES opportunities (id) ON DELETE CASCADE,
    CONSTRAINT fk_os_skill FOREIGN KEY (skill_id) REFERENCES skills (id),
    CONSTRAINT ck_os_requirement CHECK (requirement IN ('MANDATORY', 'PREFERRED'))
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci;

-- "Why do you think the CGPA cut-off is 7.0?" -> the exact quote from the email (ADR-012).
-- Quotes come from the email that created the opportunity.
CREATE TABLE opportunity_field_evidence (
    opportunity_id   BIGINT        NOT NULL,
    field_name       VARCHAR(40)   NOT NULL,
    quote            VARCHAR(500)  NOT NULL,
    CONSTRAINT pk_opportunity_field_evidence PRIMARY KEY (opportunity_id, field_name),
    CONSTRAINT fk_ofe_opportunity FOREIGN KEY (opportunity_id) REFERENCES opportunities (id) ON DELETE CASCADE
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci;

-- Which emails mention this opportunity. The email's public id, subject and date are copied
-- here so the opportunity module can list its sources without depending on the email module.
CREATE TABLE opportunity_source_emails (
    opportunity_id     BIGINT        NOT NULL,
    source_email_id    BIGINT        NOT NULL,
    email_public_id    CHAR(26)      NOT NULL,
    email_subject      VARCHAR(500)  NULL,
    email_received_at  DATETIME(6)   NOT NULL,
    relation           VARCHAR(24)   NOT NULL,   -- CREATED / DUPLICATE / UPDATED_DEADLINE / CANCELLED / OTHER
    created_at         DATETIME(6)   NOT NULL,
    CONSTRAINT pk_opportunity_source_emails PRIMARY KEY (opportunity_id, source_email_id),
    CONSTRAINT fk_ose_opportunity FOREIGN KEY (opportunity_id) REFERENCES opportunities (id) ON DELETE CASCADE,
    CONSTRAINT fk_ose_email FOREIGN KEY (source_email_id) REFERENCES source_emails (id) ON DELETE CASCADE
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci;

CREATE INDEX ix_ose_email ON opportunity_source_emails (source_email_id);

-- ------------------------------------------------------------ eligibility
-- A computed snapshot (rule list as JSON is fine here: it is rewritten whole, never edited).
CREATE TABLE eligibility_results (
    opportunity_id   BIGINT       NOT NULL,
    user_id          BIGINT       NOT NULL,
    verdict          VARCHAR(16)  NOT NULL,   -- ELIGIBLE / NOT_ELIGIBLE / UNCERTAIN
    rule_results     JSON         NOT NULL,
    profile_version  INT          NULL,
    computed_at      DATETIME(6)  NOT NULL,
    CONSTRAINT pk_eligibility_results PRIMARY KEY (opportunity_id),
    CONSTRAINT fk_er_opportunity FOREIGN KEY (opportunity_id) REFERENCES opportunities (id) ON DELETE CASCADE,
    CONSTRAINT fk_er_user FOREIGN KEY (user_id) REFERENCES users (id) ON DELETE CASCADE,
    CONSTRAINT ck_er_verdict CHECK (verdict IN ('ELIGIBLE', 'NOT_ELIGIBLE', 'UNCERTAIN'))
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci;

CREATE INDEX ix_er_user_verdict ON eligibility_results (user_id, verdict);
