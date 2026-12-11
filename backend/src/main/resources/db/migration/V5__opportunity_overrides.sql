-- V5: student corrections (docs/PRD.md FR-3.5). One row per corrected field per save, with the
-- value before and after (JSON). A field with any row here is "edited by you": later emails
-- never overwrite it.
CREATE TABLE opportunity_field_overrides (
    id              BIGINT       NOT NULL AUTO_INCREMENT,
    opportunity_id  BIGINT       NOT NULL,
    user_id         BIGINT       NOT NULL,
    field_path      VARCHAR(40)  NOT NULL,
    old_value       JSON         NULL,
    new_value       JSON         NULL,
    created_at      DATETIME(6)  NOT NULL,
    CONSTRAINT pk_opportunity_field_overrides PRIMARY KEY (id),
    CONSTRAINT fk_ofo_opportunity FOREIGN KEY (opportunity_id) REFERENCES opportunities (id) ON DELETE CASCADE,
    CONSTRAINT fk_ofo_user FOREIGN KEY (user_id) REFERENCES users (id) ON DELETE CASCADE
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci;

CREATE INDEX ix_ofo_opportunity ON opportunity_field_overrides (opportunity_id, field_path);
