CREATE TABLE test_execution_history (
    id BIGSERIAL PRIMARY KEY,
    run_id UUID NOT NULL,
    test_id VARCHAR(200) NOT NULL,
    test_type VARCHAR(50) NOT NULL,
    identity VARCHAR(100) NOT NULL,
    endpoint VARCHAR(500) NOT NULL,
    target_resource VARCHAR(150),
    expected_status INTEGER NOT NULL,
    actual_status INTEGER NOT NULL,
    passed BOOLEAN NOT NULL,
    response_body TEXT,
    executed_at TIMESTAMPTZ NOT NULL
);

CREATE INDEX idx_test_execution_history_run_id
    ON test_execution_history (run_id);
CREATE INDEX idx_test_execution_history_executed_at
    ON test_execution_history (executed_at DESC);
