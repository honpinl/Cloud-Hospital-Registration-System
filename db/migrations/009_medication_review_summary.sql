-- 009_medication_review_summary
-- A2 药师审方与用药指导 + B1 医生发布的患者版小结（教学模拟；只新增表）。

CREATE TABLE IF NOT EXISTS prescription_review (
    id                 BIGINT       NOT NULL AUTO_INCREMENT,
    prescription_id    BIGINT       NOT NULL,
    version_no         INT          NOT NULL,
    status             VARCHAR(20)  NOT NULL,
    rule_version       VARCHAR(80)  NULL,
    rule_hits_json     TEXT         NULL,
    submitted_by       BIGINT       NOT NULL,
    submitted_at       DATETIME     NOT NULL,
    reviewer_id        BIGINT       NULL,
    reviewed_at        DATETIME     NULL,
    review_comment     VARCHAR(500) NULL,
    pending_key        BIGINT GENERATED ALWAYS AS (CASE WHEN status = 'PENDING' THEN prescription_id ELSE NULL END) STORED,
    PRIMARY KEY (id),
    UNIQUE KEY uk_prescription_review_version (prescription_id, version_no),
    UNIQUE KEY uk_prescription_review_pending (pending_key),
    KEY idx_prescription_review_status (status, submitted_at),
    CONSTRAINT fk_rx_review_prescription FOREIGN KEY (prescription_id) REFERENCES prescription (id),
    CONSTRAINT fk_rx_review_submitter FOREIGN KEY (submitted_by) REFERENCES staff_account (id),
    CONSTRAINT fk_rx_review_reviewer FOREIGN KEY (reviewer_id) REFERENCES staff_account (id),
    CONSTRAINT chk_rx_review_status CHECK (status IN ('PENDING','APPROVED','RETURNED')),
    CONSTRAINT chk_rx_review_version CHECK (version_no > 0)
) ENGINE = InnoDB COMMENT = 'A2药师审方版本：待审/通过/退回，未通过禁止收费发药';

CREATE TABLE IF NOT EXISTS prescription_guidance (
    id                BIGINT       NOT NULL AUTO_INCREMENT,
    prescription_id   BIGINT       NOT NULL,
    review_id         BIGINT       NOT NULL,
    template_version  VARCHAR(80)  NOT NULL,
    guidance_json     TEXT         NOT NULL,
    published_at      DATETIME     NOT NULL,
    PRIMARY KEY (id),
    UNIQUE KEY uk_guidance_prescription (prescription_id),
    UNIQUE KEY uk_guidance_review (review_id),
    CONSTRAINT fk_guidance_prescription FOREIGN KEY (prescription_id) REFERENCES prescription (id),
    CONSTRAINT fk_guidance_review FOREIGN KEY (review_id) REFERENCES prescription_review (id)
) ENGINE = InnoDB COMMENT = 'A2药师审方通过时冻结的教学用药指导快照';

CREATE TABLE IF NOT EXISTS patient_visit_summary (
    id               BIGINT       NOT NULL AUTO_INCREMENT,
    registration_id  BIGINT       NOT NULL,
    version_no       INT          NOT NULL,
    status           VARCHAR(20)  NOT NULL,
    title            VARCHAR(200) NOT NULL,
    summary_text     TEXT         NOT NULL,
    advice_text      TEXT         NOT NULL,
    followup_note    VARCHAR(500) NULL,
    created_by       BIGINT       NOT NULL,
    created_at       DATETIME     NOT NULL,
    updated_at       DATETIME     NOT NULL,
    published_by     BIGINT       NULL,
    published_at     DATETIME     NULL,
    draft_key        BIGINT GENERATED ALWAYS AS (CASE WHEN status = 'DRAFT' THEN registration_id ELSE NULL END) STORED,
    published_key    BIGINT GENERATED ALWAYS AS (CASE WHEN status = 'PUBLISHED' THEN registration_id ELSE NULL END) STORED,
    PRIMARY KEY (id),
    UNIQUE KEY uk_summary_registration_version (registration_id, version_no),
    UNIQUE KEY uk_summary_draft_registration (draft_key),
    UNIQUE KEY uk_summary_published_registration (published_key),
    KEY idx_summary_registration_status (registration_id, status),
    CONSTRAINT fk_summary_registration FOREIGN KEY (registration_id) REFERENCES registration (id),
    CONSTRAINT fk_summary_creator FOREIGN KEY (created_by) REFERENCES staff_account (id),
    CONSTRAINT fk_summary_publisher FOREIGN KEY (published_by) REFERENCES staff_account (id),
    CONSTRAINT chk_summary_status CHECK (status IN ('DRAFT','PUBLISHED','SUPERSEDED')),
    CONSTRAINT chk_summary_version CHECK (version_no > 0)
) ENGINE = InnoDB COMMENT = 'B1医生发布的患者版小结：草稿/已发布/被新版替代，冻结版本不可覆盖';

-- A2药师审方、B1医生小结入口；沿用现有角色，不新增角色。
UPDATE staff_role
SET menu_codes = CASE WHEN menu_codes IS NULL OR TRIM(menu_codes) = '' THEN 'pharmacist.review' ELSE CONCAT(menu_codes, ',pharmacist.review') END
WHERE role_code = 'PHARMACIST' AND FIND_IN_SET('pharmacist.review', COALESCE(menu_codes, '')) = 0;
UPDATE staff_role
SET menu_codes = CASE WHEN menu_codes IS NULL OR TRIM(menu_codes) = '' THEN 'doctor.summaries' ELSE CONCAT(menu_codes, ',doctor.summaries') END
WHERE role_code = 'OUTPATIENT_DOCTOR' AND FIND_IN_SET('doctor.summaries', COALESCE(menu_codes, '')) = 0;
