CREATE TABLE security_projects (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    name VARCHAR(120) NOT NULL,
    description VARCHAR(1000),
    target_base_url VARCHAR(2048),
    graph_definition TEXT NOT NULL,
    created_at TIMESTAMPTZ NOT NULL,
    updated_at TIMESTAMPTZ NOT NULL
);

CREATE INDEX idx_security_projects_updated_at
    ON security_projects (updated_at DESC);
