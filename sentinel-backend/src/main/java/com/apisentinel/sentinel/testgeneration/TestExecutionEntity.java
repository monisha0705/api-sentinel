package com.apisentinel.sentinel.testgeneration;

import jakarta.persistence.*;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "test_execution_history")
public class TestExecutionEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "run_id", nullable = false)
    private UUID runId;

    @Column(name = "test_id", nullable = false, length = 200)
    private String testId;

    @Column(name = "test_type", nullable = false, length = 50)
    private String testType;

    @Column(nullable = false, length = 100)
    private String identity;

    @Column(nullable = false, length = 500)
    private String endpoint;

    @Column(name = "target_resource", length = 150)
    private String targetResource;

    @Column(name = "expected_state", length = 255)
    private String expectedState;

    @Column(name = "expected_status", nullable = false)
    private int expectedStatus;

    @Column(name = "actual_status", nullable = false)
    private int actualStatus;

    @Column(nullable = false)
    private boolean passed;

    @Column(name = "response_body", columnDefinition = "TEXT")
    private String responseBody;

    @Column(name = "executed_at", nullable = false)
    private Instant executedAt;

    protected TestExecutionEntity() {}

    public TestExecutionEntity(UUID runId, SecurityTestCase testCase, TestExecutionResult result) {
        this.runId = runId;
        this.testId = result.testId();
        this.testType = testCase.testType();
        this.identity = result.identity();
        this.endpoint = result.endpoint();
        this.targetResource = testCase.targetResource();
        this.expectedState = testCase.expectedState();
        this.expectedStatus = result.expectedStatus();
        this.actualStatus = result.actualStatus();
        this.passed = result.passed();
        this.responseBody = result.responseBody();
        this.executedAt = result.executedAt();
    }

    public Long getId() { return id; }
    public UUID getRunId() { return runId; }
    public String getTestId() { return testId; }
    public String getTestType() { return testType; }
    public String getIdentity() { return identity; }
    public String getEndpoint() { return endpoint; }
    public String getTargetResource() { return targetResource; }
    public String getExpectedState() { return expectedState; }
    public int getExpectedStatus() { return expectedStatus; }
    public int getActualStatus() { return actualStatus; }
    public boolean isPassed() { return passed; }
    public String getResponseBody() { return responseBody; }
    public Instant getExecutedAt() { return executedAt; }
}
