-- M1: batch tracking schema. All instants timestamptz (UTC).

CREATE TABLE program_template (
    id         bigserial PRIMARY KEY,
    key        text NOT NULL UNIQUE,
    name       text NOT NULL,
    type       text NOT NULL
);

CREATE TABLE stage (
    id                   bigserial PRIMARY KEY,
    template_id          bigint NOT NULL REFERENCES program_template (id) ON DELETE CASCADE,
    ord                  int NOT NULL,
    name                 text NOT NULL,
    duration_value       int NOT NULL CHECK (duration_value > 0),
    duration_unit        text NOT NULL CHECK (duration_unit IN ('h', 'd', 'wk', 'mo')),
    recurring_action     text,
    recurring_interval_d int CHECK (recurring_interval_d > 0),
    exit_action          text,
    auto_advance         boolean NOT NULL DEFAULT true,
    UNIQUE (template_id, ord)
);

CREATE TABLE batch (
    id         uuid PRIMARY KEY,
    name       text NOT NULL,
    type       text NOT NULL,
    status     text NOT NULL CHECK (status IN ('active', 'done', 'dropped')),
    start_at   timestamptz NOT NULL,
    notes      text,
    template_key text
);

CREATE TABLE batch_stage (
    id         uuid PRIMARY KEY,
    batch_id   uuid NOT NULL REFERENCES batch (id) ON DELETE CASCADE,
    ord        int NOT NULL,
    name       text NOT NULL,
    start_at   timestamptz NOT NULL,
    end_at     timestamptz NOT NULL,
    recurring_action     text,
    recurring_interval_d int,
    exit_action          text,
    auto_advance         boolean NOT NULL,
    active               boolean NOT NULL DEFAULT false,
    UNIQUE (batch_id, ord)
);

CREATE TABLE task (
    id           uuid PRIMARY KEY,
    batch_id     uuid NOT NULL REFERENCES batch (id) ON DELETE CASCADE,
    stage_id     uuid NOT NULL REFERENCES batch_stage (id) ON DELETE CASCADE,
    kind         text NOT NULL CHECK (kind IN ('recurring', 'exit')),
    action       text NOT NULL,
    due_at       timestamptz NOT NULL,
    status       text NOT NULL CHECK (status IN ('pending', 'done', 'skipped')),
    completed_at timestamptz,
    note         text
);

CREATE INDEX task_due_idx ON task (due_at);
CREATE INDEX task_batch_idx ON task (batch_id);
