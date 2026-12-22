CREATE TABLE study_goals (
    id BIGINT PRIMARY KEY,
    description VARCHAR(500) NOT NULL,
    start_date DATE NOT NULL,
    end_date DATE NOT NULL,
    CHECK (end_date - start_date BETWEEN 0 AND 89)
);

CREATE TABLE study_plans (
    id BIGINT PRIMARY KEY,
    goal_id BIGINT NOT NULL UNIQUE REFERENCES study_goals (id),
    title VARCHAR(120) NOT NULL,
    status VARCHAR(16) NOT NULL CHECK (status IN ('DRAFT', 'CONFIRMED')),
    version INTEGER NOT NULL DEFAULT 0 CHECK (version >= 0),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE study_plan_items (
    id BIGINT PRIMARY KEY,
    plan_id BIGINT NOT NULL REFERENCES study_plans (id),
    position INTEGER NOT NULL,
    stage VARCHAR(80) NOT NULL,
    title VARCHAR(160) NOT NULL,
    due_date DATE NOT NULL,
    estimated_minutes INTEGER NOT NULL CHECK (estimated_minutes BETWEEN 1 AND 720),
    acceptance VARCHAR(500) NOT NULL,
    status VARCHAR(16) NOT NULL CHECK (status IN ('PENDING', 'POSTPONED', 'COMPLETED', 'SKIPPED')),
    UNIQUE (plan_id, position)
);

CREATE TABLE study_records (
    id BIGINT PRIMARY KEY,
    item_id BIGINT NOT NULL REFERENCES study_plan_items (id),
    previous_status VARCHAR(16) NOT NULL CHECK (previous_status IN ('PENDING', 'POSTPONED')),
    status VARCHAR(16) NOT NULL CHECK (status IN ('POSTPONED', 'COMPLETED', 'SKIPPED')),
    previous_due_date DATE NOT NULL,
    due_date DATE NOT NULL,
    previous_estimated_minutes INTEGER NOT NULL,
    estimated_minutes INTEGER NOT NULL,
    actual_minutes INTEGER CHECK (actual_minutes BETWEEN 0 AND 1440),
    notes VARCHAR(2000),
    feedback VARCHAR(2000),
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX study_plans_recent_idx ON study_plans (updated_at DESC, id DESC);
CREATE INDEX study_records_item_idx ON study_records (item_id, id);

COMMENT ON TABLE study_goals IS '学习目标和计划日期范围';
COMMENT ON TABLE study_plans IS '草案及正式计划，用 version 防止并发覆盖';
COMMENT ON TABLE study_plan_items IS '计划下按阶段和日期组织的学习任务';
COMMENT ON TABLE study_records IS '任务延期、完成、跳过的追加式业务记录';
