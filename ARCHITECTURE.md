# API Sentinel — System Architecture

**Research Title:** A Graph-Guided, Multi-Identity Framework for Automated Detection of Authorization and Business Logic Vulnerabilities in REST APIs

**Project:** API Sentinel  
**Architecture Status:** Implemented foundation with planned research extensions  
**Primary Language:** Java 21  
**Backend Framework:** Spring Boot  
**Frontend:** React + TypeScript  
**Database:** PostgreSQL

---

## 1. Project Overview

API Sentinel is an automated REST API security testing platform designed to identify authorization weaknesses and business logic vulnerabilities through identity-aware, workflow-aware, and graph-guided security testing.

The system analyzes REST API specifications, models relationships between API operations and security entities, generates security test cases, executes HTTP requests against authorized targets, and evaluates observed behavior against expected security properties.

The research focuses on three important vulnerability categories:

- **Broken Object Level Authorization (BOLA):** Unauthorized access to resources belonging to another identity.
- **Broken Function Level Authorization (BFLA):** Unauthorized access to functions or operations restricted by role or privilege.
- **Business Logic Vulnerabilities:** Violations of valid application workflows, authorization requirements, or permitted state transitions.

API Sentinel is designed as a deterministic security analysis system. Vulnerability detection relies on explicit security models, graph relationships, test generation, HTTP execution, and evidence-based validation rather than relying on an LLM to decide whether an API is vulnerable.

The implementation uses a separate benchmark application, Sentinel Bank, to provide controlled and reproducible security testing scenarios.

## 2. Research Objectives

The primary objectives are:

1. Parse REST API specifications using OpenAPI.
2. Extract and normalize API endpoints and operations.
3. Represent security-relevant entities and relationships.
4. Model identities, roles, resources, and ownership relationships.
5. Construct a typed security graph.
6. Generate security test cases using structured rules and graph relationships.
7. Execute generated tests against authorized REST API targets.
8. Validate authorization behavior and observable workflow state changes.
9. Detect BOLA, BFLA, and business logic vulnerabilities.
10. Persist findings and supporting execution evidence.
11. Develop a controlled benchmark for reproducible experiments.
12. Evaluate the effectiveness of different test generation strategies.

The research aims to investigate whether graph-guided relationships and multi-identity testing can improve the detection of authorization and business logic vulnerabilities compared with simpler rule-based testing.

## 3. System Architecture

API Sentinel consists of three independently running applications.

### 3.1 API Sentinel — Security Scanner Backend

The main application is developed using Java and Spring Boot.

It is responsible for processing API specifications, constructing security models, generating tests, executing requests, validating results, and storing findings.

**Implemented capabilities:**

- OpenAPI specification upload and parsing.
- API endpoint and operation processing.
- Benchmark security graph construction.
- Configurable security graph construction from explicit identity, role, resource, ownership, endpoint-access and role-requirement definitions.
- Rule-based security test generation from benchmark or caller-supplied graph models.
- HTTP request execution.
- Stateful test execution.
- Response and observable state validation.
- Security finding detection.
- Finding persistence and retrieval.
- Deterministic research metric calculation (confusion matrix, precision, recall, F1, accuracy, and false positive rate) from independently labelled results.
- Comparable RULE_BASED, GRAPH_GUIDED, and HYBRID test generation.
- Explicit on-demand execution of strategy sets, with per-strategy generation/execution timings and separate persisted history runs.
- Deterministic heuristic prioritization of generated test cases with rank, score, and rationale.

**Planned extensions:**

- Persistent project, target, identity, role, ownership and authorization policy management.
- Advanced graph path exploration and adaptive prioritization beyond the current deterministic triage heuristic.
- Controlled repeated experiments with target-state reset, randomized strategy order, and aggregate statistical reporting.
- Persisted ground-truth benchmark management and automated research reporting/export.

### 3.2 Sentinel Bank — Benchmark Application

Sentinel Bank is an independent REST API application developed to act as a controlled security testing target.

It simulates selected banking operations using synthetic identities, accounts, and payments.

**Implemented capabilities:**

- Payment creation.
- Payment approval.
- Payment retrieval.
- Secure and vulnerable execution configurations.
- Synthetic benchmark users and database records.
- Stateful payment workflow testing.

The benchmark provides an environment in which the scanner can test whether unauthorized identities can perform restricted operations or cause invalid workflow transitions.

The scanner communicates with Sentinel Bank exclusively through HTTP requests.

It must not directly inspect the benchmark application's database or internal implementation to determine whether a vulnerability exists.

### 3.3 React Frontend

The frontend is developed using React and TypeScript.

It provides an interface for interacting with the scanner.

**Implemented capabilities:**

- Overview dashboard.
- OpenAPI specification upload and endpoint listing.
- Security graph visualization.
- Security test generation, multi-strategy comparison, test prioritization, and explicit test execution.
- Test execution result and recent history display.
- Persisted finding retrieval and display.
- Research metric calculation and strategy comparison using externally reviewed labels.

**Planned extensions:**

- Persistent project and target configuration.
- Form-based identity, role, ownership, and policy management beyond JSON model input.
- Persistent scan history pagination, filtering, and monitoring.
- Richer evidence filtering and export.
- Controlled experiment orchestration and automated report export.

The frontend is a presentation and configuration layer. Security analysis and vulnerability validation are performed by the backend.

## 4. High-Level Architecture Diagram

```text
                         USER
                           |
                           v
                  REACT FRONTEND
                     PORT 5173
                           |
                      REST / JSON
                           |
                           v
                API SENTINEL BACKEND
                  SPRING BOOT :8080
                           |
          +----------------+----------------+
          |                |                |
          v                v                v
     OPENAPI          SECURITY TEST      FINDING
     PROCESSING       GENERATION         MANAGEMENT
          |                |                |
          +----------------+----------------+
                           |
                           v
                    GRAPH ENGINE
                           |
                           v
                    HTTP EXECUTOR
                           |
                      HTTP REQUESTS
                           |
                           v
                  SENTINEL BANK API
                  SPRING BOOT :8081
                           |
                           v
                    HTTP RESPONSES
                           |
                           v
                  VALIDATION ENGINE
                           |
                           v
                   FINDING DETECTION
                           |
                           v
                    POSTGRESQL
```

**Application boundaries:**

- React frontend communicates with API Sentinel.
- API Sentinel communicates with Sentinel Bank through HTTP.
- API Sentinel maintains its own database.
- Sentinel Bank maintains a separate database.
- The scanner does not access the benchmark database directly.

## 5. Technology Stack

| Layer | Technology |
|---|---|
| Main backend language | Java 21 |
| Backend framework | Spring Boot |
| Benchmark application | Java and Spring Boot |
| Frontend | React 19 |
| Frontend language | TypeScript |
| Frontend tooling | Vite |
| Graph visualization | React Flow (`@xyflow/react`) |
| Frontend icons | Lucide React |
| Database | PostgreSQL 17 |
| Persistence | Spring Data JPA |
| Database migrations | Flyway |
| API specification | OpenAPI |
| API parsing | Swagger Parser |
| Graph processing | JGraphT |
| HTTP execution | Java HTTP Client |
| Backend testing | JUnit 5 |
| Frontend development | Node.js and npm |

The technology stack identifies the primary technologies used or specified for the implementation. Individual library usage and version compatibility should be verified against the actual dependency files before publication.

## 6. Main Backend Architecture

The backend is organized around distinct responsibilities in the security testing pipeline.

### 6.1 OpenAPI Specification Processing

**Purpose:** Convert an API specification into structured endpoint information.

Responsibilities:

- Accept OpenAPI specification uploads.
- Parse API paths and HTTP methods.
- Extract operation information.
- Process relevant request and response definitions.
- Identify path parameters.
- Produce structured API information for downstream processing.

The parser extracts API structure. It does not assume that an endpoint is vulnerable based on its name or HTTP method.

### 6.2 Security Graph Construction

**Purpose:** Represent relationships relevant to security testing.

The graph provides a structured representation of API operations and security-related entities.

Potential node categories include:

- Identity
- Role
- Resource
- Endpoint
- Workflow state

Potential edge relationships include:

- `HAS_ROLE`
- `OWNS`
- `ACCESSES`
- `MODIFIES`
- `APPROVES`
- `CREATES`
- `REQUIRES_ROLE`
- `REQUIRES_STATE`
- `PRODUCES_STATE`
- `TRANSITIONS_TO`

Responsibilities:

- Construct graph representations.
- Maintain typed relationships.
- Identify relevant entity combinations.
- Support graph traversal.
- Provide structured relationships for test generation.

The benchmark graph builder includes the synthetic Alice, Bob, and Admin identities and benchmark resources. A separate configurable graph builder accepts caller-supplied identities, roles, resources, ownership relationships, endpoint-resource access, endpoint role requirements, workflow states, valid transitions, and endpoint workflow-state policies. The graph uses a directed multigraph so different typed relationships between the same pair of nodes are retained.

OpenAPI parsing extracts endpoint structure; it does not infer ownership or authorization policy from an arbitrary specification. The current model is request-supplied and is not persisted as a reusable graph snapshot.

The frontend visualizes both benchmark and configurable graphs. A deterministic risk-based test prioritization API is implemented; advanced multi-hop path exploration and adaptive graph prioritization remain future extensions.

### 6.3 Security Test Generation

**Purpose:** Generate structured security test cases.

The implemented generators support BOLA and BFLA scenarios from benchmark or caller-supplied security models. Current BOLA generation is read-oriented and targets GET endpoints; mutation-oriented BOLA cases for PUT, PATCH, and DELETE are not generated yet.

A generated test case may contain:

- Test identifier.
- Target endpoint.
- HTTP method.
- Test identity.
- Authentication context.
- Request parameters.
- Request body.
- Expected security behavior.
- Test rationale.

The generator creates test definitions. HTTP execution is handled separately.

Three generation strategies are implemented and exposed through POST /api/v1/tests/generate/strategies:

**RULE_BASED** enumerates identity/resource/endpoint and identity/role/endpoint combinations from the supplied model without graph traversal.

**GRAPH_GUIDED** uses typed graph adjacency relationships to generate BOLA and BFLA cases.

**HYBRID** combines both outputs and deduplicates semantically equivalent cases.

Generation counts and single-run generation durations are returned. The duration is a diagnostic measurement, not a statistically reliable benchmark result. The strategy execution endpoint can execute generated sets on demand, record each request and run, and automatically detect/persist BOLA and BFLA findings. It does not reset target state or conduct controlled repeated trials.

### 6.4 HTTP Execution Engine

**Purpose:** Execute generated test cases against authorized API targets.

Responsibilities:

- Construct HTTP requests.
- Apply the relevant test identity context.
- Execute requests against the target API.
- Capture response status codes.
- Capture response information.
- Handle execution failures.
- Record execution evidence.

The execution engine is responsible for communication with the target application.

### 6.5 Stateful Workflow Testing

**Purpose:** Evaluate security behavior across multiple related API operations.

Single-request testing may not reveal business logic vulnerabilities because the security impact can depend on the state created by an earlier request.

API Sentinel includes both the dedicated Sentinel Bank payment benchmark and an operator-defined generic workflow runner with observable state oracles.

The payment benchmark workflow includes:

1. Creating a payment.
2. Attempting payment approval.
3. Retrieving the payment.
4. Checking the resulting state.

This makes it possible to evaluate not only the HTTP response but also the observable effect of an operation on application state.

### 6.6 Validation Engine

**Purpose:** Determine whether observed API behavior violates expected security properties.

Responsibilities:

- Evaluate HTTP responses.
- Compare observed behavior with expected security behavior.
- Evaluate observable state changes.
- Detect unauthorized operations.
- Identify invalid workflow transitions.
- Distinguish unsuccessful execution from a confirmed security violation.

An HTTP 200 response alone is not sufficient evidence of a vulnerability.

Similarly, an HTTP 403 response alone does not prove that every relevant security property is correctly enforced.

Validation must consider the expected operation, identity, resource, and relevant observable application state.

### 6.7 Finding Detection and Persistence

**Purpose:** Record security issues supported by execution evidence.

Finding information includes:

- Finding identifier.
- Vulnerability category.
- Affected endpoint.
- Expected behavior.
- Observed behavior.
- Supporting execution information.
- Detection timestamp.

The current implementation persists security findings in the API Sentinel database.

The implemented finding categories include:

- BOLA
- BFLA
- BUSINESS_LOGIC

Further extensions should include richer evidence records, confidence classifications, severity assessment, scan identifiers, and exportable reports.

### 6.8 Research Evaluation Engine

The research evaluation component currently calculates confusion-matrix counts, precision, recall, F1 score, accuracy, and false positive rate from manually reviewed Boolean labels. It can compare prediction arrays from multiple completed strategies against the same ground-truth array. It does not create ground truth or run a controlled experiment automatically.

The strategy generation/execution APIs provide counts and per-strategy generation and execution timings. Controlled state reset, randomized/repeated trials, statistical aggregation, and automated reporting remain future work.

Evaluation dimensions include:

- Vulnerability detection rate.
- Precision.
- Recall.
- F1 score.
- False positive rate.
- Endpoint coverage.
- Test generation count.
- Execution time.
- Resource consumption.

The comparison between RULE_BASED, GRAPH_GUIDED, and HYBRID approaches must use equivalent benchmark scenarios and execution budgets.

Research conclusions must be based on actual experimental results rather than assumed improvements.

## 7. Sentinel Bank Benchmark Architecture

Sentinel Bank is a separate Spring Boot application.

It acts as the target application used to evaluate API Sentinel.

### 7.1 Implemented API Endpoints

| Method | Endpoint | Purpose |
|---|---|---|
| POST | `/api/payments` | Create a payment |
| POST | `/api/payments/{paymentId}/approve` | Approve a payment |
| GET | `/api/payments/{paymentId}` | Retrieve a payment |

These are the payment workflow endpoints verified in the current implementation.

Additional account and administrative endpoints may be introduced as the benchmark expands.

### 7.2 Benchmark Identities

The benchmark database includes synthetic test identities and associated account records.

The security testing environment includes customer identities and an administrative identity.

The benchmark uses synthetic data rather than real banking information.

### 7.3 Secure and Vulnerable Configurations

Sentinel Bank supports controlled secure and vulnerable configurations for testing selected authorization behaviors.

The payment approval scenario is particularly important.

**Secure behavior:**

- An unauthorized customer attempts to approve a payment.
- The API rejects the operation.
- The payment remains in its expected state.

**Vulnerable behavior:**

- An unauthorized customer attempts to approve a payment.
- The API accepts the unauthorized operation.
- The payment state changes unexpectedly.

The scanner evaluates the observable HTTP behavior and payment state to identify the security violation.

### 7.4 Ground Truth

Each benchmark scenario should have:

- A documented vulnerability category.
- A secure expected outcome.
- A vulnerable expected outcome.
- A reproducible execution procedure.
- A ground-truth classification.

Ground-truth labels are necessary for calculating detection effectiveness and false positive rates.

## 8. Database Architecture

API Sentinel and Sentinel Bank use separate PostgreSQL databases.

### 8.1 API Sentinel Database

**Database:** `api_sentinel_db`

The implemented migrations create `security_findings`, `test_execution_history`, and `security_projects`. The `security_projects` table stores project metadata, an optional target base URL, and a serialized validated security graph definition. Credentials are never stored in project snapshots.

The findings table persists detected security issues and indexes severity, vulnerability type, and detection timestamp. The execution-history table stores per-request results, response evidence, and run IDs, with indexes for run grouping and recent-history retrieval.

The project API provides create, list, retrieve, update, and delete operations for reusable project/target configuration and graph snapshots. The graph is reconstructed from its persisted definition when loaded; graph nodes and edges are not yet normalized into separate relational tables.

Potential future entities include:

- Projects.
- Targets.
- API specifications.
- API endpoints.
- Test identities.
- Roles.
- Resources.
- Ownership relationships.
- Security policies.
- Workflow definitions.
- Graph snapshots.
- Scans.
- Generated test cases.
- Execution records.
- Evidence records.
- Findings.
- Research experiments.

These additional entities must be introduced through database migrations before they can be considered implemented persistence functionality.

### 8.2 Sentinel Bank Database

**Database:** `sentinel_bank_db`

The benchmark application maintains its own database.

Implemented migrations include tables for:

- `bank_users`
- `accounts`
- `payments`
- `payment_events`

The database contains synthetic benchmark identities and account records used during testing.

### 8.3 Database Isolation

The two applications must remain logically separate.

API Sentinel stores scanner information and detected findings.

Sentinel Bank stores benchmark application data and payment state.

Communication between the applications takes place through HTTP.

The scanner must not query the Sentinel Bank database directly.

## 9. Security and Safety Requirements

API Sentinel is designed for authorized security testing.

The following requirements guide implementation and future development:

1. Scan only explicitly authorized targets.
2. Use the local benchmark environment during development.
3. Bind the scanner and benchmark services to loopback interfaces by default; expose them only behind appropriate authentication and network controls.
4. Do not resolve remote references from uploaded OpenAPI documents.
5. Limit uploaded specification size.
6. Validate the configured target URL, require an exact host allowlist, and keep test requests on the configured target origin.
7. Permit plain HTTP only for loopback development targets; require HTTPS for remote targets because Basic Authentication credentials are sent with requests.
8. Enforce connection and request timeouts.
9. Review generated requests and explicitly invoke execution before sending state-changing operations to a target.
10. Avoid uncontrolled concurrent requests and bound strategy execution to 100 generated requests per invocation.
11. Keep credentials in environment configuration; do not commit them.
12. Never log plaintext passwords or authentication tokens.
13. Treat captured response evidence as potentially sensitive.
14. Record execution history and finding evidence.
15. Distinguish confirmed findings from suspected or inconclusive results.

Stateful testing must be performed with controlled test data and predictable cleanup procedures.

## 10. Deployment Architecture

During development, the applications run as separate local services.

| Component | Development Port |
|---|---:|
| React frontend | 5173 |
| API Sentinel backend | 8080 |
| Sentinel Bank backend | 8081 |
| PostgreSQL | 5432 |

The two application databases are logically separated.

The frontend communicates with the scanner backend.

The scanner backend communicates with the benchmark application through its REST API.

Docker Compose is a planned deployment mechanism for defining and running the complete environment. Its implementation and configuration should be tracked separately from the current local development setup.

## 11. Research Evaluation Methodology

The central research question is whether graph-guided, multi-identity testing can improve automated detection of authorization and business logic vulnerabilities in REST APIs.

The proposed evaluation compares:

1. RULE_BASED
2. GRAPH_GUIDED
3. HYBRID

### 11.1 Experimental Environment

The experiments should use:

- A controlled benchmark application.
- Documented vulnerability scenarios.
- Synthetic identities.
- Known expected outcomes.
- Equivalent execution budgets.
- Reproducible test configurations.

### 11.2 Evaluation Metrics

**True Positive (TP):** A vulnerable scenario correctly identified.

**False Positive (FP):** A secure scenario incorrectly reported as vulnerable.

**False Negative (FN):** A vulnerable scenario not detected.

**Precision:**

`TP / (TP + FP)`

**Recall:**

`TP / (TP + FN)`

**F1 Score:**

`2 × Precision × Recall / (Precision + Recall)`

**False Positive Rate:**

`FP / (FP + TN)`

Additional metrics:

- Vulnerability detection rate.
- Endpoint coverage.
- Security model coverage.
- Number of generated test cases.
- Test execution time.
- Resource consumption.

### 11.3 Experimental Fairness

All approaches should be evaluated using equivalent:

- Benchmark targets.
- Ground-truth vulnerability scenarios.
- Test identities.
- Request budgets.
- Execution time limits.
- Network conditions.

The classification unit should be a unique ground-truth vulnerability scenario rather than an individual HTTP request.

Experiments should record configurations, seeds where applicable, and execution results.

### 11.4 Research Limitations

The evaluation must document:

- Benchmark coverage limitations.
- API specification limitations.
- Authentication and identity modelling assumptions.
- State observability limitations.
- Test generation constraints.
- False positive and false negative cases.

The research must not claim that graph-guided testing is superior without supporting experimental evidence.

## 12. Implementation Status

The project distinguishes between implemented functionality and planned research extensions.

| Component | Current status |
|---|---|
| Spring Boot scanner foundation and OpenAPI parsing | Implemented |
| Benchmark and configurable security graph construction | Implemented API; graph models are request-supplied, not persisted |
| Typed graph relationships including workflow states and transitions | Implemented |
| Graph-guided BOLA/BFLA test generation | Implemented; BOLA supports GET, PUT, PATCH and DELETE probes with a single path parameter |
| RULE_BASED, GRAPH_GUIDED, and HYBRID test generation | Implemented |
| Deterministic test prioritization with score and rationale | Implemented heuristic; not a probability model |\n| Graph-evidence-aware prioritization | Implemented bounded graph-evidence bonus for explicit BOLA ownership/access and BFLA missing-role relationships |\n| Graph-evidence-aware prioritization | Implemented bounded graph-evidence bonus for explicit BOLA ownership/access and BFLA missing-role relationships |
| HTTP request execution with target host allowlist, remote HTTPS requirement, bounded batches, and per-request failure recording | Implemented |
| Stateful payment benchmark execution | Implemented; local payment fixture automation is explicitly gated to the loopback benchmark target |
| Operator-defined sequential workflow execution and state-oracle checking | Implemented; 50-action cap and preflight validation |
| Finding detection for BOLA, BFLA, and business-logic scenarios | Implemented |
| Finding persistence and retrieval | Implemented |
| HTTP and workflow execution history persistence | Implemented |
| Research metric calculation including false positive rate | Implemented API |
| Strategy prediction comparison against supplied ground truth | Implemented API/UI |
| On-demand execution of multiple strategy sets | Implemented; 100-request cap, per-strategy history, automatic BOLA/BFLA finding detection and persistence; no target reset or repeated controlled HTTP trials |\n| Repeated generation-only experiments | Implemented; seeded randomized strategy order, 1–30 repetitions, persisted trials and aggregate generation timing statistics |\n| Generation experiment evidence export | Implemented CSV export of persisted per-trial generation measurements |
| React frontend for specification, graph, test, findings, prioritization and metric workflows | Implemented |
| Persistent project and target configuration management | Implemented API and React workspace; credentials are not stored |\n| Persisted reusable security graph snapshots | Implemented as validated serialized graph definitions in project records |
| Persisted graph snapshots and policy management | Planned extension |
| Mutation-oriented BOLA generation | Implemented for PUT, PATCH and DELETE; target-specific payload validation may require manual interpretation |\n| Bounded multi-hop graph path exploration | Implemented through POST /api/v1/graph/paths; maximum depth 8 and maximum 100 paths |
| Learned/adaptive scheduling based on measured outcomes | Planned extension; current graph-aware priority is a deterministic heuristic |
| Controlled repeated HTTP experiments with target reset and detector outcome aggregation | Planned extension; generation-only repeated trials are implemented |
| Automated research reporting/export | Planned extension |

**Status note:** Implemented means the code and integration are present in the repository. Runtime correctness and compatibility still require the project test/build validation. Planned means the feature is not yet established as implemented functionality.

This table should be updated as features are developed and tested.

## 13. Engineering Principles

1. Deterministic security analysis takes priority over AI-generated conclusions.
2. Every confirmed finding must be supported by execution evidence.
3. The scanner and benchmark target must remain independent.
4. Security policies must be explicit and testable.
5. Graph exploration must be bounded and reproducible.
6. Modules must have clearly defined responsibilities.
7. Security test generation and HTTP execution must remain separate concerns.
8. Stateful tests must evaluate observable application behavior.
9. Every major feature must have automated tests.
10. No feature is considered complete until it is implemented and verified.
11. Research results must be based on actual benchmark executions.
12. Architectural documentation must reflect the current implementation.

## 14. Remaining Development Roadmap

The following items are the remaining engineering extensions. Core scanner, benchmark, configurable graph, strategy generation/execution, prioritization, metrics, and frontend foundations are already present.

### Stage 1 — Persistent Platform Management

- Project and target management.
- Persisted identity, role, ownership, and authorization policy models.
- Persisted API specifications and reusable graph snapshots.

### Stage 2 — Broader Authorization Coverage

- Mutation-oriented BOLA test generation for PUT, PATCH, and DELETE.
- More flexible path-parameter-to-resource bindings.
- Broader role and permission policy modelling.

### Stage 3 — Advanced Graph Exploration

- Bounded multi-hop path exploration.
- Workflow-aware candidate generation from state-transition policies.
- Learned prioritization from measured outcomes; current graph-evidence weighting is a deterministic heuristic.

### Stage 4 — Controlled Research Experiments

- Target-state reset and fixture orchestration.
- Randomized strategy execution order.
- Repeated trials with fixed request budgets.
- Aggregate statistics and reproducibility metadata.

### Stage 5 — Evidence and Reporting

- Persisted ground-truth scenario catalogue.
- Finding and execution evidence export.
- Automated detector-evaluation and cross-run HTTP experiment reporting; generation trial CSV export is implemented.

### Stage 6 — Operational Extensions

- History filtering and pagination.
- More granular scan configuration and monitoring.
- Additional benchmark applications and vulnerability scenarios.

Deployment and research-paper writing are tracked separately from this development roadmap.

## 15. Conclusion

API Sentinel provides an implementation foundation for automated REST API security testing using structured security models, graph construction, multi-identity test generation, HTTP execution, and evidence-based validation.

Its separate benchmark application enables controlled testing of authorization weaknesses and stateful business logic vulnerabilities.

The research direction extends this foundation toward advanced graph-guided test generation and comparative evaluation against rule-based and hybrid approaches.

The architecture is intended to evolve alongside the implementation. All research claims and implementation status statements must be supported by verifiable code and experimental evidence.

---

**Architecture Status:** Core scanner, configurable security graph (including workflow states, transitions, and endpoint state policies), graph-guided BOLA/BFLA generation, configurable sequential workflow execution, stateful benchmark workflow, execution history, findings, and frontend workflows implemented. Controlled experiment orchestration, adaptive graph prioritization, and automated reporting remain under development. Project/target configuration, graph snapshot persistence, mutation-oriented BOLA probes, and bounded graph path exploration have implementation support.
