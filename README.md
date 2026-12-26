# API Sentinel

### A Graph-Guided, Multi-Identity Framework for Automated Detection of Authorization and Business Logic Vulnerabilities in REST APIs

API Sentinel is a research-oriented REST API security testing platform that investigates authorization weaknesses and business logic vulnerabilities through structured security modelling, multi-identity testing, graph-based relationships, and evidence-driven validation.

The platform processes OpenAPI specifications, constructs security representations, generates security test cases, executes HTTP requests against authorized targets, and evaluates observed responses and application state changes against expected security properties.

It consists of three independent applications:

- **API Sentinel Backend:** Java and Spring Boot security analysis engine.
- **Sentinel Bank:** Independent synthetic banking API used as a controlled benchmark.
- **API Sentinel Frontend:** React and TypeScript interface for interacting with the scanner.

> **Research principle:** Vulnerability detection is based on explicit security models, deterministic test generation, observable HTTP behavior, and evidence-backed validation. An LLM is not used to decide whether a vulnerability exists.

---

## Table of Contents

1. [Research Motivation](#1-research-motivation)
2. [Research Objectives](#2-research-objectives)
3. [Current Capabilities](#3-current-capabilities)
4. [System Workflow](#4-system-workflow)
5. [System Architecture](#5-system-architecture)
6. [Technology Stack](#6-technology-stack)
7. [Repository Structure](#7-repository-structure)
8. [Benchmark Demonstration](#8-benchmark-demonstration)
9. [Getting Started](#9-getting-started)
10. [Configuration](#10-configuration)
11. [Running the Applications](#11-running-the-applications)
12. [Testing and Build](#12-testing-and-build)
13. [API Endpoints](#13-api-endpoints)
14. [Database Architecture](#14-database-architecture)
15. [Security and Responsible Use](#15-security-and-responsible-use)
16. [Research Evaluation](#16-research-evaluation)
17. [Implementation Status and Limitations](#17-implementation-status-and-limitations)
18. [Documentation](#18-documentation)

---

## 1. Research Motivation

REST API authorization vulnerabilities frequently depend on relationships that cannot be understood by examining an endpoint in isolation.

A single API request may not reveal whether:

- A customer can access another customer's resource.
- A lower-privileged identity can invoke a restricted operation.
- An operation can be performed in an invalid business workflow state.
- A sequence of requests can cause an unauthorized application state transition.

Traditional endpoint-oriented testing may fail to capture these relationships, particularly when multiple identities and dependent operations are involved.

API Sentinel investigates a model-driven approach that represents security-relevant relationships between identities, roles, resources, endpoints, and workflow states.

The research explores how these relationships can support more systematic authorization and business logic security testing.

### Vulnerability categories

| Category | Description |
|---|---|
| BOLA | Broken Object Level Authorization: unauthorized access to another identity's resources |
| BFLA | Broken Function Level Authorization: unauthorized access to restricted API operations |
| Business Logic | Violations of expected business workflows, authorization requirements, or valid state transitions |

## 2. Research Objectives

The project aims to:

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
12. Evaluate different test generation strategies using measurable research metrics.

The central research question is whether graph-guided, multi-identity testing can improve automated detection of authorization and business logic vulnerabilities compared with simpler testing approaches.

## 3. Current Capabilities

The current implementation provides the following capabilities.

### OpenAPI processing

- Upload an OpenAPI specification.
- Parse API paths and operations.
- Extract relevant endpoint information.
- Process path-level and operation-level parameters, including OpenAPI parameter overrides, and request-body requirements.

### Security graph construction

- Build the original Sentinel Bank benchmark graph.
- Build configurable graphs from caller-supplied identities, roles, resources, ownerships, endpoint-resource access relationships, and endpoint role requirements.
- Validate duplicate identifiers, missing references, endpoint methods, and endpoint paths.
- Represent workflow states, valid state transitions, endpoint preconditions, and resulting states.
- Visualize both benchmark and configurable graphs in the frontend.

The configurable graph is an explicit security model supplied by the operator. OpenAPI parsing extracts endpoint structure; it does not automatically infer ownership or authorization policy from an arbitrary specification. The frontend's example model is aligned with Sentinel Bank's `/api/accounts/{id}` and `/api/payments/{id}/approve` routes; replace the model's identities, resources, and endpoints when targeting another API.

### Security test generation

- Generate read-oriented BOLA tests for GET endpoints from cross-identity resource ownership and endpoint access relationships.
- Generate BFLA tests from endpoint role requirements and identities that lack the required role.
- Generate comparable `RULE_BASED`, `GRAPH_GUIDED`, and deduplicated `HYBRID` test sets from the same explicit security model, with generation counts and elapsed time.
- Prioritize generated test cases using deterministic vulnerability-class and operation-risk heuristics, with a score and rationale.
- Explicitly execute generated strategy sets against the configured allowlisted target, persist each strategy as a separate execution-history run, and automatically detect and persist BOLA/BFLA findings from the results.
- Resolve a single endpoint path parameter from an associated resource identifier so generated requests use concrete paths.
- Support custom identity and role names without requiring Alice, Bob, or a CUSTOMER role.

### HTTP execution

- Execute generated test cases against the configured target host.
- Use benchmark credentials or per-identity credentials configured outside the graph model.
- Capture observed HTTP status, response evidence, and execution timestamps. Strategy-level generation and execution durations are reported separately.
- Continue batch execution when an individual request fails; failed requests are represented with status code 0 and persisted as unsuccessful execution records.
- Persist recent HTTP test execution records with run identifiers and expose the latest 200 records.
- Keep endpoint requests on the configured target host and apply request timeouts.
- Limit a single direct execution batch to 100 cases, multi-strategy execution to 100 generated requests, and configurable workflows to 50 action steps.

### Stateful workflow testing

- Execute the dedicated Sentinel Bank payment authorization scenario.
- Execute operator-defined sequential workflows with initial and final state-read oracles.
- Check workflow invariants and expected HTTP responses.
- Persist generic workflow action and state-verification requests in execution history.

### Finding detection and persistence

- Evaluate execution results against expected security behavior.
- Detect authorization and business logic findings.
- Persist findings in PostgreSQL.
- Retrieve persisted findings through the findings API.

### Frontend

The React frontend provides views for:

- Overview dashboard.
- Uploaded specifications.
- Security graph.
- Test runs.
- Persisted findings.
- Research evaluation metrics and strategy comparisons.
- Test prioritization and multi-strategy generation/execution results.

The implementation scope and remaining research work are described in [Implementation Status and Limitations](#17-implementation-status-and-limitations).

## 4. System Workflow

The main security testing workflow is:

```text
       OpenAPI Specification
                |
                v
        Specification Upload
                |
                v
         OpenAPI Parsing
                |
                v
      Endpoint Representation
                |
                v
      Security Graph Building
                |
                v
       Security Test Generation
                |
                v
          HTTP Execution
                |
                v
        Target REST API
                |
                v
       Response / State Analysis
                |
                v
        Finding Detection
                |
                v
       Finding Persistence
                |
                v
        Results in Frontend
```

The graph-guided generator currently supports BOLA and BFLA test generation. Business-logic workflows can be supplied as explicit scenarios with state-read oracles; the dedicated payment benchmark is also available. Successful generic workflow runs, including their state-verification requests, are persisted in execution history.

## 5. System Architecture

API Sentinel consists of three independent applications.

### 5.1 API Sentinel Backend

The main security scanner is developed using Java and Spring Boot.

Responsibilities include:

- OpenAPI specification processing.
- Security graph construction.
- Security test generation.
- HTTP request execution.
- Stateful test execution.
- Response and state validation.
- Finding detection.
- Finding persistence and retrieval.

### 5.2 Sentinel Bank

Sentinel Bank is an independent Spring Boot REST API developed as a controlled benchmark target.

It simulates selected banking operations using synthetic identities, accounts, and payments.

Its purpose is to provide reproducible scenarios for evaluating authorization enforcement and business logic behavior.

The scanner communicates with Sentinel Bank through HTTP requests. It does not directly inspect the benchmark database to determine whether a vulnerability exists.

### 5.3 React Frontend

The frontend uses React and TypeScript.

It provides the interface for uploading specifications, interacting with security testing workflows, and inspecting results.

Security test generation and validation remain backend responsibilities.

### Architecture diagram

```mermaid
flowchart TD
    U[User] --> UI[React + TypeScript Frontend]

    UI -->|REST / JSON| BE[API Sentinel Backend]

    BE --> OA[OpenAPI Parser]
    BE --> SG[Security Graph Builder]

    SG --> TG[Security Test Generator]
    TG --> EX[HTTP Test Executor]

    EX -->|HTTP Requests| BANK[Sentinel Bank REST API]

    BANK -->|HTTP Responses| VAL[Validation Engine]

    VAL --> FD[Finding Detection]
    FD --> DB[(API Sentinel PostgreSQL)]

    DB --> BE
    BE --> UI

    BANK --> BANKDB[(Sentinel Bank PostgreSQL)]
```

### Application boundaries

- Frontend communicates with the scanner backend.
- Scanner backend communicates with Sentinel Bank over HTTP.
- API Sentinel maintains its own database.
- Sentinel Bank maintains a separate database.
- The scanner does not directly access the benchmark database.

## 6. Technology Stack

| Layer | Technologies |
|---|---|
| Backend language | Java 21 |
| Backend framework | Spring Boot 4 |
| API specification | OpenAPI |
| API parsing | Swagger Parser |
| Graph modelling | JGraphT |
| Persistence | Spring Data JPA |
| Database | PostgreSQL 17 |
| Database migrations | Flyway |
| Target API security | Spring Security |
| Frontend | React 19, TypeScript |
| Frontend tooling | Vite |
| Graph visualization | `@xyflow/react` |
| Styling | Tailwind CSS |
| Icons | Lucide React |
| HTTP client | Axios |
| Backend testing | JUnit 5, Spring Boot Test |
| Build tools | Maven, npm |

## 7. Repository Structure

```text
api-sentinel/
│
├── sentinel-backend/
│   └── src/
│       ├── main/
│       │   ├── java/
│       │   │   └── Controllers, graph, services,
│       │   │       test generation and findings
│       │   └── resources/
│       │       └── Configuration and Flyway migrations
│       └── test/
│           └── java/
│
├── sentinel-bank/
│   └── src/
│       ├── main/
│       │   ├── java/
│       │   └── resources/
│       │       └── Target configuration and migrations
│       └── test/
│
├── sentinel-frontend/
│   └── src/
│       ├── api/
│       ├── App.tsx
│       ├── SpecificationsPage.tsx
│       ├── SecurityGraphPage.tsx
│       ├── TestRunsPage.tsx
│       └── FindingsPage.tsx
│
├── ARCHITECTURE.md
├── API_CONTRACTS.md
├── DATABASE_SCHEMA.md
└── README.md
```

## 8. Benchmark Demonstration

Sentinel Bank provides a controlled payment workflow used to demonstrate stateful authorization testing.

The scenario creates a payment using a customer identity, attempts to approve the payment using that same customer identity, and then retrieves the payment to inspect its resulting state.

### Secure versus vulnerable behavior

| Check | Secure mode | Vulnerable mode |
|---|---:|---:|
| Payment creation | HTTP 201 | HTTP 201 |
| Unauthorized approval | HTTP 403 | HTTP 200 |
| Final payment state | `PENDING` | `APPROVED` |
| Expected invariant | Preserved | Violated |

### Interpretation

In secure mode:

- The customer creates a payment.
- The customer attempts an unauthorized approval.
- The API rejects the approval.
- The payment remains `PENDING`.

In vulnerable mode:

- The customer creates a payment.
- The customer attempts the same unauthorized approval.
- The API accepts the operation.
- The payment changes to `APPROVED`.

API Sentinel detects the unauthorized state transition and persists a high-severity business logic finding with supporting execution evidence.

This is a demonstrated benchmark scenario, not a claim that every possible payment workflow or business logic vulnerability is covered.

## 9. Getting Started

### Prerequisites

Install:

- Java Development Kit (JDK) 21.
- Apache Maven.
- Node.js and npm.
- PostgreSQL 17 or a compatible supported version.

### Clone the repository

```bash
git clone https://github.com/monisha0705/api-sentinel.git

cd api-sentinel
```

### Database preparation

Create the two application databases and a separate scanner test database:

| Purpose | Database | Database user |
|---|---|---|
| API Sentinel application | `api_sentinel_db` | `sentinel_app` |
| Sentinel Bank benchmark | `sentinel_bank_db` | `bank_app` |
| API Sentinel integration tests (test-only) | `api_sentinel_test_db` | `sentinel_app` |

The test database is used by the backend integration-test profile and must be created before running the backend test suite. Do not point integration tests at a database containing data you need to preserve.

Use separate database users with only the permissions required by their respective applications.

Flyway migrations are included separately in both applications.

The benchmark also requires synthetic test identities and matching credentials expected by the scanner.

Provision benchmark credentials locally. Never commit credentials to Git.

## 10. Configuration

Set environment variables in the shell used to start each application.

The following values are placeholders.

### API Sentinel Backend

| Variable | Purpose |
|---|---|
| `API_SENTINEL_DB_PASSWORD` | Password for the `sentinel_app` database user |
| `API_SENTINEL_ALICE_PASSWORD` | Benchmark Alice identity password |
| `API_SENTINEL_BOB_PASSWORD` | Benchmark Bob identity password |
| `API_SENTINEL_ADMIN_PASSWORD` | Benchmark Admin identity password |
| `SENTINEL_TARGET_ALLOWED_HOSTS` | Comma-separated exact target host allowlist (defaults to `127.0.0.1,localhost`) |
| `SENTINEL_TARGET_PAYMENT_FIXTURE_ENABLED` | Enables automatic payment fixture creation only for the local Sentinel Bank benchmark (default in `application.properties`: `true`; keep disabled for other targets) |

Default backend port: `8080`.

Default target base URL: `http://127.0.0.1:8081`.

The scanner permits only exact hosts listed in `sentinel.target.allowed-hosts` (environment variable `SENTINEL_TARGET_ALLOWED_HOSTS`). The default allowlist is `127.0.0.1,localhost`. Add a remote hostname only when you have explicit authorization to test that host. Remote targets must use HTTPS because benchmark credentials are sent with requests; plain HTTP is restricted to loopback development targets. The configured endpoint path is also constrained to the configured target host. Automatic payment fixture creation is separately gated by `sentinel.target.payment-fixture-enabled` and only runs for loopback targets when the generated case targets the benchmark `payments` resource.

Both Spring Boot services bind to `127.0.0.1` by default for local development. The scanner limits OpenAPI uploads to 5 MB and applies HTTP connection/request timeouts. Do not expose either service publicly without adding suitable authentication, authorization, and deployment controls.

### Configurable graph identities

For identities supplied through `/api/v1/graph/build/configurable` and
`/api/v1/tests/generate/configurable`, HTTP execution can use per-identity
credentials configured in Spring properties. The identity ID must contain only
letters, digits, underscore, dot, or hyphen (maximum 100 characters).

Example properties (supply values through environment variables; do not commit
real credentials):

```properties
sentinel.credentials.identities.user-a.username=${API_SENTINEL_USER_A_USERNAME:}
sentinel.credentials.identities.user-a.password=${API_SENTINEL_USER_A_PASSWORD:}
sentinel.credentials.identities.user-b.username=${API_SENTINEL_USER_B_USERNAME:}
sentinel.credentials.identities.user-b.password=${API_SENTINEL_USER_B_PASSWORD:}
```

The username defaults to the identity ID when omitted. A password is mandatory
at execution time. Benchmark identities Alice, Bob, and Admin retain their
existing dedicated environment variables. These credentials only configure
authentication for the target; the security graph itself must never contain
passwords or tokens.

### Sentinel Bank

| Variable | Purpose |
|---|---|
| `SENTINEL_BANK_DB_PASSWORD` | Password for the `bank_app` database user |
| `SENTINEL_BANK_AUTHORIZATION_MODE` | `SECURE` or `VULNERABLE` |

Default benchmark port: `8081`.

Default authorization mode: `SECURE`.

### PowerShell configuration example

Replace each placeholder with your own local value.

```powershell
$env:API_SENTINEL_DB_PASSWORD = "<scanner-database-password>"
$env:API_SENTINEL_ALICE_PASSWORD = "<benchmark-alice-password>"
$env:API_SENTINEL_BOB_PASSWORD = "<benchmark-bob-password>"
$env:API_SENTINEL_ADMIN_PASSWORD = "<benchmark-admin-password>"

$env:SENTINEL_BANK_DB_PASSWORD = "<benchmark-database-password>"
$env:SENTINEL_BANK_AUTHORIZATION_MODE = "SECURE"
```

Never place real passwords in source files, README examples, screenshots, issue reports, or commits.

## 11. Running the Applications

Run the applications in separate terminals from the repository root.

### 1. Start Sentinel Bank

```powershell
mvn -f .\sentinel-bank\pom.xml spring-boot:run
```

Sentinel Bank:

```text
http://127.0.0.1:8081
```

### 2. Start API Sentinel Backend

```powershell
mvn -f .\sentinel-backend\pom.xml spring-boot:run
```

Backend:

```text
http://127.0.0.1:8080
```

Health endpoint:

```http
GET http://127.0.0.1:8080/actuator/health
```

### 3. Start the Frontend

Open another terminal:

```powershell
cd .\sentinel-frontend

npm install

npm run dev
```

Frontend:

```text
http://localhost:5173
```

The Vite development proxy forwards `/api` and `/actuator` requests to the backend at `http://127.0.0.1:8080`.

### Local development ports

| Component | Port |
|---|---:|
| React frontend | 5173 |
| API Sentinel backend | 8080 |
| Sentinel Bank backend | 8081 |
| PostgreSQL | 5432 |

## 12. Testing and Build

### Run backend tests

From the repository root:

```powershell
mvn -f .\sentinel-backend\pom.xml test
```

### Build the frontend

```powershell
cd .\sentinel-frontend

npm run build
```

The frontend build runs TypeScript project compilation followed by the Vite production build.

### Run Sentinel Bank tests

```powershell
mvn -f .\sentinel-bank\pom.xml test
```

The Sentinel Bank test context uses the configured benchmark database. Keep the scanner integration-test database separate from the application database.

Record actual test and build results when documenting a release or research milestone.

## 13. API Endpoints

The following scanner endpoints are implemented in the current backend.

| Method | Endpoint | Purpose |
|---|---|---|
| POST | `/api/v1/specifications/upload` | Upload and parse an OpenAPI document |
| POST | `/api/v1/graph/build` | Build and return the benchmark security graph |
| POST | `/api/v1/graph/build/configurable` | Build a graph from caller-supplied identities, roles, resources, ownership and endpoint policies |\n| POST | `/api/v1/graph/paths` | Explore bounded directed multi-hop paths between graph nodes |\n| POST | `/api/v1/projects` | Create a persistent project, target configuration and security graph snapshot |\n| GET | `/api/v1/projects` | List saved security projects |\n| GET | `/api/v1/projects/{id}` | Retrieve a saved project and graph snapshot |\n| PUT | `/api/v1/projects/{id}` | Update project metadata, target and graph snapshot |\n| DELETE | `/api/v1/projects/{id}` | Delete a saved project |
| POST | `/api/v1/tests/generate` | Generate benchmark security test cases |
| POST | `/api/v1/tests/generate/configurable` | Generate BOLA/BFLA cases from an explicit security graph model |
| POST | `/api/v1/tests/generate/strategies` | Generate comparable RULE_BASED, GRAPH_GUIDED, and HYBRID test sets |
| POST | `/api/v1/tests/prioritize` | Rank generated test cases using transparent deterministic triage heuristics |\n| POST | `/api/v1/tests/prioritize/graph` | Add bounded graph-evidence weighting to BOLA/BFLA test prioritization |
| POST | `/api/v1/tests/execute/strategies` | Execute each strategy set, persist separate run history, and detect/persist BOLA/BFLA findings |
| POST | `/api/v1/tests/execute` | Execute supplied test cases and persist execution history |
| GET | `/api/v1/tests/history` | Retrieve the latest 200 persisted HTTP and workflow-step executions |
| POST | `/api/v1/tests/execute/stateful` | Execute the stateful payment approval benchmark scenario |
| POST | `/api/v1/tests/execute/workflow` | Execute an operator-defined sequence and verify a resource state invariant |
| POST | `/api/v1/findings/detect` | Detect and persist findings from execution results |
| POST | `/api/v1/findings/detect/stateful` | Detect and persist a stateful payment business logic finding |
| POST | `/api/v1/findings/detect/workflow` | Detect and persist a configurable workflow invariant violation |
| GET | `/api/v1/findings` | Retrieve persisted findings |
| POST | `/api/v1/research/metrics` | Calculate metrics for one completed labelled result set |
| POST | `/api/v1/research/metrics/compare` | Compare multiple completed strategy prediction sets against shared ground truth |\n| POST | `/api/v1/research/experiments/generation` | Run reproducible repeated generation-only trials with randomized strategy order and aggregate timing statistics |
| GET | `/api/v1/research/experiments` | List persisted generation experiments |
| GET | `/api/v1/research/experiments/{id}` | Retrieve one persisted generation experiment |\n| GET | `/api/v1/research/experiments/{id}/export` | Export per-trial generation measurements as CSV |

For request and response structures, see [API_CONTRACTS.md](API_CONTRACTS.md).

The implemented backend is the source of truth where older documentation differs.

## 14. Database Architecture

API Sentinel and Sentinel Bank maintain separate PostgreSQL databases.

### API Sentinel database

Database: `api_sentinel_db`

The current implementation includes:

- `security_findings` for persisted vulnerability findings.
- `test_execution_history` for HTTP execution evidence, grouped by run ID.\n- `security_projects` for reusable project metadata, optional target base URL, and serialized validated graph definitions.

Flyway migrations create both tables and their supporting indexes.

### Sentinel Bank database

Database: `sentinel_bank_db`

Implemented migrations create:

- `bank_users`
- `accounts`
- `payments`
- `payment_events`

The database stores synthetic benchmark identities, accounts, and payment workflow data.

### Database isolation

The scanner stores security testing results and findings.

Sentinel Bank stores benchmark application data.

Communication between the applications occurs through HTTP rather than direct database access.

For further schema details, see [DATABASE_SCHEMA.md](DATABASE_SCHEMA.md).

## 15. Security and Responsible Use

API Sentinel is intended for authorized security testing, controlled benchmarks, and academic research.

- Only test APIs that you own or have explicit permission to assess.
- Use Sentinel Bank for local experimentation.
- Keep scanner and target database credentials separate.
- Store secrets in environment variables or a secrets manager.
- Never commit passwords or authentication tokens.
- Use synthetic benchmark data.
- Review state-changing tests and target scope before execution.
- Do not expose vulnerable benchmark configurations to the public internet.
- Treat captured request and response evidence as potentially sensitive.

## 16. Research Evaluation

The proposed research evaluation compares three test generation strategies:

1. `RULE_BASED`
2. `GRAPH_GUIDED`
3. `HYBRID`

The comparison should use equivalent benchmark scenarios, test identities, request budgets, and execution constraints. A deterministic metrics endpoint is available to calculate standard classification metrics from paired ground-truth and predicted labels. A repeated generation-only experiment endpoint is also available for seeded randomized strategy-order trials and aggregate generation-time statistics. Neither creates ground truth or establishes detector accuracy.

### Evaluation metrics

| Metric | Purpose |
|---|---|
| True Positives | Vulnerable scenarios correctly detected |
| False Positives | Secure scenarios incorrectly reported |
| False Negatives | Vulnerable scenarios missed |
| Precision | Proportion of reported findings that are correct |
| Recall | Proportion of vulnerable scenarios detected |
| F1 Score | Harmonic mean of precision and recall |
| False Positive Rate | Proportion of secure scenarios incorrectly flagged |
| Endpoint Coverage | Proportion of relevant endpoints tested |
| Execution Time | Time required to complete testing |

Formulas:

**Precision**

`TP / (TP + FP)`

**Recall**

`TP / (TP + FN)`

**F1 Score**

`2 × Precision × Recall / (Precision + Recall)`

**False Positive Rate**

`FP / (FP + TN)`

The classification unit should be a unique ground-truth vulnerability scenario, not an individual HTTP request.

Metrics and comparative claims should be published only after controlled experiments have been executed and documented.

## 17. Implementation Status and Limitations

The project currently has a working security testing foundation.

| Component | Status |
|---|---|
| Spring Boot scanner foundation | Implemented |
| OpenAPI upload and parsing | Implemented |
| Security graph construction | Implemented |
| BOLA/BFLA test generation | Implemented; graph-guided BOLA generation includes GET, PUT, PATCH and DELETE probes |
| HTTP request execution | Implemented; per-request failures are retained in batch results, and batch/workflow request counts are bounded |
| Stateful payment and operator-defined workflow execution | Implemented; workflow action and state-oracle requests are persisted together |
| Response and state validation | Implemented |
| Finding detection | Implemented |
| Finding persistence and retrieval | Implemented |
| Sentinel Bank payment workflow | Implemented |
| React frontend foundation | Implemented |
| Explicit configurable identity, role, resource and endpoint policy graph input | Implemented API foundation |
| Expanded workflow and policy modelling | Partially implemented; explicit workflow states, transitions, policies and operator-defined state-oracle scenarios are supported |
| Deterministic risk-based test prioritization | Implemented heuristic API/UI foundation; scores are triage hints, not probabilities |
| Persistent project, target configuration and graph snapshots | Implemented backend CRUD API; credentials remain outside project storage |\n| Bounded multi-hop graph path exploration | Implemented API with depth and result caps |\n| Graph-evidence-aware adaptive prioritization | Implemented bounded deterministic heuristic; not a learned probability model |
| Multi-strategy generation and explicit execution (RULE_BASED, GRAPH_GUIDED, HYBRID) | Implemented API/UI foundation; timings and execution history are returned, and BOLA/BFLA findings are automatically detected and persisted |
| Research metric calculation and comparison from labelled results | Implemented API foundation; manually supplied ground truth and predictions are required |
| Generation-only experiment orchestration | Implemented; seeded randomized strategy order, 1–30 repetitions, persisted trials and aggregate timing statistics |\n| Controlled repeated HTTP experiments | Partially implemented; strategy execution exists, while safe target reset and repeated detector-outcome aggregation remain planned |
| Generation experiment trial export | Implemented CSV export for persisted generation-only trials |\n| Automated detector evaluation reporting | Planned extension |
| Production deployment and hardening | Planned extension |

### Research limitations

The current benchmark does not represent every possible REST API architecture or vulnerability scenario.

Further work is required in:

- Benchmark scenario expansion.
- Multi-hop graph path exploration and adaptive graph prioritization.
- General-purpose identity and authorization modelling.
- Broader business workflow coverage.
- Advanced graph exploration.
- Reproducible comparative experiments.
- Production security hardening.
- Quantitative evaluation and reporting.

Implementation status must be updated as features are completed and verified.

## 18. Documentation

| Document | Description |
|---|---|
| [ARCHITECTURE.md](ARCHITECTURE.md) | System architecture, modules, application boundaries, and roadmap |
| [API_CONTRACTS.md](API_CONTRACTS.md) | Scanner API endpoints and request/response contracts |
| [DATABASE_SCHEMA.md](DATABASE_SCHEMA.md) | Implemented database migrations and proposed schema design |

---

**Project:** API Sentinel

**Research Focus:** Graph-guided, multi-identity REST API authorization and business logic security testing.

**Development Principle:** Every implemented feature and research claim must be supported by verifiable code, tests, or experimental evidence.

## AI-Assisted Development Acknowledgement

AI tools were used as development assistants for selected implementation, debugging, documentation, and workflow-automation tasks. Project design decisions, integration, validation, and research responsibility remain with the project author. AI assistance is acknowledged here for transparency; it is not represented as a GitHub account contributor or co-author.
