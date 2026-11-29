-- Phase 3 foundation: operational records only. Apply through an approved migration process.
-- Do not load the Phase 2 synthetic demo records into this schema.

CREATE TABLE app_user (
    user_id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    public_id BINARY(16) NOT NULL,
    display_name VARCHAR(160) NOT NULL,
    role_code VARCHAR(32) NOT NULL,
    account_status VARCHAR(24) NOT NULL DEFAULT 'PENDING',
    created_at TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    updated_at TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6),
    PRIMARY KEY (user_id),
    UNIQUE KEY uq_app_user_public_id (public_id),
    KEY ix_app_user_role_status (role_code, account_status),
    CONSTRAINT ck_app_user_role CHECK (role_code IN ('COMPLAINANT','INVESTIGATOR','FORENSIC_ANALYST','ADMINISTRATOR')),
    CONSTRAINT ck_app_user_status CHECK (account_status IN ('PENDING','ACTIVE','SUSPENDED','CLOSED'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE cyber_case (
    case_id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    public_reference VARCHAR(32) NOT NULL,
    category_code VARCHAR(48) NOT NULL,
    title VARCHAR(200) NOT NULL,
    description TEXT NOT NULL,
    jurisdiction_code VARCHAR(32) NULL,
    case_status VARCHAR(24) NOT NULL DEFAULT 'SUBMITTED',
    priority_code VARCHAR(16) NOT NULL DEFAULT 'UNTRIAGED',
    created_by BIGINT UNSIGNED NOT NULL,
    created_at TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    updated_at TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6),
    closed_at TIMESTAMP(6) NULL,
    PRIMARY KEY (case_id),
    UNIQUE KEY uq_case_public_reference (public_reference),
    KEY ix_case_status_created (case_status, created_at),
    KEY ix_case_category_created (category_code, created_at),
    CONSTRAINT fk_case_creator FOREIGN KEY (created_by) REFERENCES app_user(user_id),
    CONSTRAINT ck_case_status CHECK (case_status IN ('SUBMITTED','TRIAGE','ASSIGNED','INVESTIGATION','EXAMINATION','REVIEW','ON_HOLD','CLOSED')),
    CONSTRAINT ck_case_priority CHECK (priority_code IN ('UNTRIAGED','LOW','NORMAL','HIGH','URGENT'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE case_assignment (
    assignment_id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    case_id BIGINT UNSIGNED NOT NULL,
    assignee_id BIGINT UNSIGNED NOT NULL,
    assignment_role VARCHAR(24) NOT NULL,
    assigned_by BIGINT UNSIGNED NOT NULL,
    assigned_at TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    ended_at TIMESTAMP(6) NULL,
    reason VARCHAR(500) NULL,
    PRIMARY KEY (assignment_id),
    KEY ix_assignment_case_active (case_id, ended_at),
    KEY ix_assignment_assignee_active (assignee_id, ended_at),
    CONSTRAINT fk_assignment_case FOREIGN KEY (case_id) REFERENCES cyber_case(case_id),
    CONSTRAINT fk_assignment_assignee FOREIGN KEY (assignee_id) REFERENCES app_user(user_id),
    CONSTRAINT fk_assignment_actor FOREIGN KEY (assigned_by) REFERENCES app_user(user_id),
    CONSTRAINT ck_assignment_role CHECK (assignment_role IN ('INVESTIGATOR','FORENSIC_ANALYST','SUPERVISOR'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE case_participant (
    participant_id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    case_id BIGINT UNSIGNED NOT NULL,
    participant_role VARCHAR(24) NOT NULL,
    display_label VARCHAR(160) NOT NULL,
    -- Sensitive identity/contact fields must be encrypted by the application before storage.
    contact_ciphertext VARBINARY(4096) NULL,
    contact_key_version VARCHAR(32) NULL,
    counsel_name_ciphertext VARBINARY(2048) NULL,
    counsel_contact_ciphertext VARBINARY(4096) NULL,
    created_at TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    PRIMARY KEY (participant_id),
    KEY ix_participant_case (case_id),
    CONSTRAINT fk_participant_case FOREIGN KEY (case_id) REFERENCES cyber_case(case_id),
    CONSTRAINT ck_participant_role CHECK (participant_role IN ('COMPLAINANT','RESPONDENT','WITNESS','COUNSEL','OTHER'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE evidence_item (
    evidence_id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    public_id BINARY(16) NOT NULL,
    case_id BIGINT UNSIGNED NOT NULL,
    evidence_type VARCHAR(32) NOT NULL,
    description VARCHAR(1000) NOT NULL,
    source_reference VARCHAR(1000) NOT NULL,
    acquisition_method VARCHAR(160) NULL,
    authority_basis VARCHAR(500) NULL,
    collected_by BIGINT UNSIGNED NOT NULL,
    collected_at TIMESTAMP(6) NOT NULL,
    collected_timezone VARCHAR(64) NOT NULL,
    original_filename VARCHAR(255) NULL,
    media_type VARCHAR(160) NULL,
    byte_length BIGINT UNSIGNED NULL,
    storage_object_key VARBINARY(1024) NULL,
    storage_key_version VARCHAR(32) NULL,
    hash_algorithm VARCHAR(16) NULL,
    hash_value VARBINARY(128) NULL,
    item_status VARCHAR(24) NOT NULL DEFAULT 'REGISTERED',
    created_at TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    PRIMARY KEY (evidence_id),
    UNIQUE KEY uq_evidence_public_id (public_id),
    KEY ix_evidence_case (case_id, created_at),
    CONSTRAINT fk_evidence_case FOREIGN KEY (case_id) REFERENCES cyber_case(case_id),
    CONSTRAINT fk_evidence_collector FOREIGN KEY (collected_by) REFERENCES app_user(user_id),
    CONSTRAINT ck_evidence_type CHECK (evidence_type IN ('IMAGE','VIDEO','CHAT','EMAIL','DOCUMENT','URL','LOG','DEVICE_EXPORT','OTHER')),
    CONSTRAINT ck_evidence_status CHECK (item_status IN ('REGISTERED','QUARANTINED','PRESERVED','IN_EXAMINATION','SEALED','DISPOSED')),
    CONSTRAINT ck_evidence_hash_pair CHECK ((hash_algorithm IS NULL AND hash_value IS NULL) OR (hash_algorithm IS NOT NULL AND hash_value IS NOT NULL))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE evidence_custody_event (
    custody_event_id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    evidence_id BIGINT UNSIGNED NOT NULL,
    event_type VARCHAR(24) NOT NULL,
    from_user_id BIGINT UNSIGNED NULL,
    to_user_id BIGINT UNSIGNED NULL,
    from_location VARCHAR(255) NULL,
    to_location VARCHAR(255) NULL,
    purpose VARCHAR(500) NOT NULL,
    condition_note VARCHAR(500) NULL,
    recorded_by BIGINT UNSIGNED NOT NULL,
    occurred_at TIMESTAMP(6) NOT NULL,
    recorded_at TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    PRIMARY KEY (custody_event_id),
    KEY ix_custody_evidence_time (evidence_id, occurred_at),
    CONSTRAINT fk_custody_evidence FOREIGN KEY (evidence_id) REFERENCES evidence_item(evidence_id),
    CONSTRAINT fk_custody_from FOREIGN KEY (from_user_id) REFERENCES app_user(user_id),
    CONSTRAINT fk_custody_to FOREIGN KEY (to_user_id) REFERENCES app_user(user_id),
    CONSTRAINT fk_custody_actor FOREIGN KEY (recorded_by) REFERENCES app_user(user_id),
    CONSTRAINT ck_custody_type CHECK (event_type IN ('INTAKE','TRANSFER','ACCESS','SEAL','UNSEAL','EXPORT','DISPOSITION'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE case_note (
    note_id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    case_id BIGINT UNSIGNED NOT NULL,
    evidence_id BIGINT UNSIGNED NULL,
    note_type VARCHAR(24) NOT NULL,
    body TEXT NOT NULL,
    author_id BIGINT UNSIGNED NOT NULL,
    created_at TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    supersedes_note_id BIGINT UNSIGNED NULL,
    PRIMARY KEY (note_id),
    KEY ix_note_case_time (case_id, created_at),
    CONSTRAINT fk_note_case FOREIGN KEY (case_id) REFERENCES cyber_case(case_id),
    CONSTRAINT fk_note_evidence FOREIGN KEY (evidence_id) REFERENCES evidence_item(evidence_id),
    CONSTRAINT fk_note_author FOREIGN KEY (author_id) REFERENCES app_user(user_id),
    CONSTRAINT fk_note_supersedes FOREIGN KEY (supersedes_note_id) REFERENCES case_note(note_id),
    CONSTRAINT ck_note_type CHECK (note_type IN ('OBSERVATION','INTERPRETATION','CONCLUSION','ACTION','GENERAL'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE legal_mapping_review (
    mapping_id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    case_id BIGINT UNSIGNED NOT NULL,
    jurisdiction_code VARCHAR(32) NOT NULL,
    statute_reference VARCHAR(255) NOT NULL,
    statute_version_date DATE NULL,
    alleged_conduct TEXT NOT NULL,
    elements_and_evidence JSON NOT NULL,
    rationale TEXT NOT NULL,
    review_status VARCHAR(20) NOT NULL DEFAULT 'DRAFT',
    created_by BIGINT UNSIGNED NOT NULL,
    reviewed_by BIGINT UNSIGNED NULL,
    reviewed_at TIMESTAMP(6) NULL,
    created_at TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    PRIMARY KEY (mapping_id),
    KEY ix_legal_mapping_case (case_id, created_at),
    CONSTRAINT fk_mapping_case FOREIGN KEY (case_id) REFERENCES cyber_case(case_id),
    CONSTRAINT fk_mapping_creator FOREIGN KEY (created_by) REFERENCES app_user(user_id),
    CONSTRAINT fk_mapping_reviewer FOREIGN KEY (reviewed_by) REFERENCES app_user(user_id),
    CONSTRAINT ck_mapping_status CHECK (review_status IN ('DRAFT','PENDING_REVIEW','APPROVED','RETURNED'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE audit_event (
    audit_event_id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    actor_id BIGINT UNSIGNED NOT NULL,
    case_id BIGINT UNSIGNED NULL,
    evidence_id BIGINT UNSIGNED NULL,
    event_type VARCHAR(48) NOT NULL,
    event_time TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    request_id BINARY(16) NULL,
    details JSON NULL,
    PRIMARY KEY (audit_event_id),
    KEY ix_audit_case_time (case_id, event_time),
    KEY ix_audit_evidence_time (evidence_id, event_time),
    KEY ix_audit_actor_time (actor_id, event_time),
    CONSTRAINT fk_audit_actor FOREIGN KEY (actor_id) REFERENCES app_user(user_id),
    CONSTRAINT fk_audit_case FOREIGN KEY (case_id) REFERENCES cyber_case(case_id),
    CONSTRAINT fk_audit_evidence FOREIGN KEY (evidence_id) REFERENCES evidence_item(evidence_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
