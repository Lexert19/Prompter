CREATE EXTENSION IF NOT EXISTS ltree;
CREATE EXTENSION IF NOT EXISTS pg_trgm;

CREATE TABLE project_knowledge (
    id          BIGSERIAL PRIMARY KEY,
    project_id  BIGINT NOT NULL REFERENCES project(id) ON DELETE CASCADE,
    path        ltree NOT NULL,
    value       TEXT NOT NULL,
    created_at  TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at  TIMESTAMPTZ NOT NULL DEFAULT now(),
    CONSTRAINT uq_project_knowledge_project_path UNIQUE (project_id, path)
);

CREATE INDEX idx_project_knowledge_path
    ON project_knowledge USING GIST (path);

CREATE INDEX idx_project_knowledge_value_trgm
    ON project_knowledge USING GIN (value gin_trgm_ops);