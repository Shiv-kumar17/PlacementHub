-- V4: change history for opportunities (docs/PRD.md FR-3.6: follow-ups are applied as change
-- events, never as new opportunities). One row per deadline change, cancellation or notice.
CREATE TABLE opportunity_events (
    id               BIGINT        NOT NULL AUTO_INCREMENT,
    opportunity_id   BIGINT        NOT NULL,
    type             VARCHAR(32)   NOT NULL,   -- DEADLINE_CHANGED / CANCELLED / SHORTLIST_NOTICE / ...
    old_value        VARCHAR(300)  NULL,       -- e.g. the previous deadline (ISO-8601 UTC)
    new_value        VARCHAR(300)  NULL,
    source_email_id  BIGINT        NULL,       -- the email that caused it; NULL if that email was deleted
    email_public_id  CHAR(26)      NULL,
    email_subject    VARCHAR(500)  NULL,
    created_at       DATETIME(6)   NOT NULL,
    CONSTRAINT pk_opportunity_events PRIMARY KEY (id),
    CONSTRAINT fk_oe_opportunity FOREIGN KEY (opportunity_id) REFERENCES opportunities (id) ON DELETE CASCADE,
    CONSTRAINT fk_oe_email FOREIGN KEY (source_email_id) REFERENCES source_emails (id) ON DELETE SET NULL
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci;

CREATE INDEX ix_opportunity_events_opp ON opportunity_events (opportunity_id, created_at);
