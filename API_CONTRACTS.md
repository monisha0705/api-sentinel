# API Sentinel — Implemented API Contracts

## 1. Purpose and scope

This document describes the HTTP contracts currently implemented by the API Sentinel scanner backend and the separate Sentinel Bank benchmark application.

It is an implementation reference, not a specification of every planned platform capability. The contracts below were checked against the Spring Boot controller and DTO/record definitions on the `main` branch.

## 2. Services and local base URLs

| Service | Default base URL | Purpose |
|---|---|---|
| API Sentinel backend | `http://127.0.0.1:8080` | Specification parsing, graph construction, test generation/execution, finding detection and retrieval |
| Sentinel Bank benchmark | `http://127.0.0.1:8081` | Target REST API exercised by the scanner |
| Frontend dev server | `http://localhost:5173` | React application; development proxy forwards `/api` and `/actuator` to the backend |

Scanner endpoints use the `/api/v1` prefix. Sentinel Bank is a separate target service and its routes do not use that scanner prefix.

## 3. Conventions

- Requests and responses use JSON unless an endpoint explicitly consumes multipart form data.
- The specification upload endpoint expects a multipart field named `file`.
- The controller methods return their DTOs/lists directly. Do not assume a universal `data` or `meta` response envelope.
- The request/response shapes below reflect the Java records and controller signatures. Validation and error behavior should be treated as endpoint-specific.
- The scanner's benchmark HTTP requests use configured benchmark identities. This is separate from authentication for users of the scanner application.

## 4. API Sentinel backend endpoints

### 4.1 Upload and parse an OpenAPI specification

**POST** `/api/v1/specifications/upload`

Content type: `multipart/form-data`

Upload limit: 5 MB per request. External `$ref` resources are not resolved by the parser; include required definitions in the uploaded document or use local references.

Form field:

| Name | Type | Description |
|---|---|---|
| `file` | File | OpenAPI specification content |

Successful response: `200 OK`, a JSON array of `EndpointSummary` objects.

Example response:

```json
[
  {
    "path": "/api/accounts/{accountId}",
    "method": "GET",
    "operationId": "getAccount",
    "summary": "Get account",
    "tags": ["accounts"],
    "parameterCount": 1,
    "requestBodyRequired": false
  }
]
```

The `EndpointSummary` fields are:
- `path`: endpoint path
- `method`: HTTP method
- `operationId`: OpenAPI operation ID
- `summary`: operation summary
- `tags`: operation tags
- `parameterCount`: number of parameters
- `requestBodyRequired`: whether the operation requires a request body

An empty file returns `400 Bad Request` with a text message. An invalid specification returns `400 Bad Request` with the parser error message. A file-read failure returns `500 Internal Server Error` with a text message.

### 4.2 Build the security graph

**POST** `/api/v1/graph/build`

Content type: `application/json`

Request body: a JSON array of `EndpointSummary` objects. The controller also permits an absent body; in that case the service receives `null` and builds its benchmark graph.

Successful response: `200 OK`, a `SecurityGraphResponse`.

```json
{
  "nodeCount": 2,
  "relationshipCount": 1,
  "nodes": [
    {
      "id": "node-id",
      "type": "ENDPOINT",
      "name": "Get account",
      "description": "Example graph node"
    }
  ],
  "relationships": [
    {
      "source": "node-id",
      "target": "resource-id",
      "relationship": "ACCESSES",
      "description": "Example graph relationship"
    }
  ]
}
```

The example identifiers, enum values and descriptions are illustrative. The response fields are `nodeCount`, `relationshipCount`, `nodes` and `relationships`. Each node contains `id`, `type`, `name` and `description`; each relationship contains `source`, `target`, `relationship` and `description`.

### 4.3 Build a configurable security graph

**POST** `/api/v1/graph/build/configurable`

Content type: `application/json`

This endpoint accepts an explicit authorization model rather than applying the synthetic Alice/Bob/Admin benchmark assumptions.

Example request:

```json
{
  "identities": [
    {"id": "user-a", "name": "User A", "description": "Reader"},
    {"id": "user-b", "name": "User B", "description": "Reader"}
  ],
  "roles": [
    {"id": "role-reader", "name": "CUSTOMER", "description": "Customer role"},
    {"id": "role-admin", "name": "ADMIN", "description": "Administrator"}
  ],
  "resources": [
    {"id": "document-1", "name": "Document 1", "description": "First document"},
    {"id": "document-2", "name": "Document 2", "description": "Second document"}
  ],
  "identityRoles": [
    {"identityId": "user-a", "roleId": "role-reader"},
    {"identityId": "user-b", "roleId": "role-reader"}
  ],
  "ownerships": [
    {"identityId": "user-a", "resourceId": "document-1"},
    {"identityId": "user-b", "resourceId": "document-2"}
  ],
  "endpointAccesses": [
    {"endpointId": "GET:/api/documents/{documentId}", "resourceId": "document-1"},
    {"endpointId": "GET:/api/documents/{documentId}", "resourceId": "document-2"}
  ],
  "endpointRoleRequirements": [
    {"endpointId": "DELETE:/api/documents/{documentId}", "roleId": "role-admin"}
  ],
  "endpoints": [
    {
      "path": "/api/documents/{documentId}",
      "method": "GET",
      "operationId": "getDocument",
      "summary": "Get document",
      "tags": ["documents"],
      "parameterCount": 1,
      "requestBodyRequired": false
    },
    {
      "path": "/api/documents/{documentId}",
      "method": "DELETE",
      "operationId": "deleteDocument",
      "summary": "Delete document",
      "tags": ["documents"],
      "parameterCount": 1,
      "requestBodyRequired": false
    },
    {
      "path": "/api/documents/{documentId}/approve",
      "method": "POST",
      "operationId": "approveDocument",
      "summary": "Approve document",
      "tags": ["documents"],
      "parameterCount": 1,
      "requestBodyRequired": false
    }
  ],
  "workflowStates": [
    {"id": "pending", "name": "PENDING", "description": "Awaiting approval"},
    {"id": "approved", "name": "APPROVED", "description": "Approved"}
  ],
  "workflowTransitions": [
    {"fromStateId": "pending", "toStateId": "approved"}
  ],
  "endpointWorkflowPolicies": [
    {
      "endpointId": "POST:/api/documents/{documentId}/approve",
      "requiredStateId": "pending",
      "resultingStateId": "approved"
    }
  ]
}
```

The response uses the same `SecurityGraphResponse` structure as section 4.2. IDs referenced by ownership, access, role-policy, workflow transition, and endpoint workflow-policy relationships must exist in the corresponding lists. Unknown references and duplicate IDs are rejected.

This endpoint models caller-supplied relationships; it does not infer ownership or role policies from OpenAPI alone. Credential configuration remains separate.

### 4.4 Generate security test cases from a configurable graph

**POST** `/api/v1/tests/generate/configurable`

Content type: `application/json`

Request body: the same `SecurityGraphDefinition` structure as section 4.3.

Successful response: `200 OK`, a JSON array of `SecurityTestCase` objects. The generator uses the supplied identity-role, ownership, endpoint-access and endpoint-role relationships to produce applicable BOLA and BFLA test cases. BOLA generation supports GET, PUT, PATCH, and DELETE endpoints with one path parameter bound to a resource. GET probes expect an authorization-safe 404 response; mutation probes expect 403. PUT/PATCH probes send an empty JSON object, so target-specific required-field validation may produce a non-authorization response and should be reviewed as inconclusive rather than a confirmed authorization result. BOLA generation applies to any identity with at least one `OWNS` relationship; it does not require a benchmark-specific role name. BFLA generation uses the endpoint's `REQUIRES_ROLE` relationships.

### 4.5 Generate test sets using multiple strategies

**POST** `/api/v1/tests/generate/strategies`

Content type: `application/json`

Request body contains a `definition` using the `SecurityGraphDefinition` structure from section 4.3 and a `strategies` array containing one or more of `RULE_BASED`, `GRAPH_GUIDED`, and `HYBRID`.

```json
{
  "definition": {
    "identities": [],
    "roles": [],
    "resources": [],
    "identityRoles": [],
    "ownerships": [],
    "endpointAccesses": [],
    "endpointRoleRequirements": [],
    "endpoints": []
  },
  "strategies": ["RULE_BASED", "GRAPH_GUIDED", "HYBRID"]
}
```

Successful response is an array of strategy results containing `strategy`, `generatedTestCount`, `generationTimeMillis`, and `testCases`. Generation time is a single-run measurement and should not be treated as a statistically reliable performance result without repeated controlled trials. RULE_BASED enumerates identity/resource/endpoint and identity/role/endpoint combinations directly from the supplied model. GRAPH_GUIDED uses graph adjacency relationships. HYBRID returns the deduplicated union. Generation time is a single-run measurement and should not be treated as a statistically reliable performance result without repeated controlled trials.

### 4.6 Execute generated strategy sets

**POST** `/api/v1/tests/execute/strategies`

Content type: `application/json`

Request body: the same `TestGenerationStrategyRequest` used by section 4.5. The service generates each requested strategy set, executes its HTTP requests sequentially against the configured allowlisted target, and persists each strategy as a separate execution-history run.

Successful response is an array containing `strategy`, `generatedTestCount`, `generationTimeMillis`, `executionTimeMillis`, `executedTestCount`, `passedTestCount`, `executionResults`, and `findings`. Detected BOLA/BFLA findings are persisted automatically for each strategy run. Individual request failures are represented in `executionResults` with `actualStatus: 0` and do not abort the remaining requests in that strategy.

This endpoint performs real HTTP requests. Review the generated test cases, target host allowlist, credentials, and any potentially state-changing operations before invoking it. It does not reset target state between strategies; controlled reset and repeated-trial orchestration remain future work. A single invocation is limited to 100 generated requests across all requested strategies.

### 4.7 Prioritize generated test cases

**POST** `/api/v1/tests/prioritize`

Content type: `application/json`

Request body: a JSON array of `SecurityTestCase` objects.

Successful response is an ordered array of objects containing `priorityRank`, `priorityScore`, `rationale`, and `testCase`. Scores use deterministic weights: base score BUSINESS_LOGIC 90, BFLA 80, BOLA 75, STATE_VERIFICATION 20, and other types 40; method additions DELETE +15, PUT/PATCH +12, POST +10; request body +3; precondition +4; expected-state assertion +4; and specific target resource +2. Scores are capped at 100. Ties preserve the original input order.

The score is a transparent triage heuristic only. It is not a probability, a learned model, or an empirically validated estimate of vulnerability likelihood. An empty list returns an empty list; null input or null entries are rejected.

### 4.7.1 Graph-evidence-aware prioritization

**POST** `/api/v1/tests/prioritize/graph`

Request body contains `testCases` (an array of `SecurityTestCase`) and `definition` (a `SecurityGraphDefinition`). The endpoint applies the deterministic base triage score, then adds a bounded 10-point graph-evidence bonus when the supplied graph confirms a cross-identity ownership/access relationship for a BOLA case or a missing required role for a BFLA case. The response contains `graphPriorityRank`, `originalPriorityRank`, `graphPriorityScore`, `rationale`, and `testCase`. This is a transparent heuristic, not a probability or learned risk model.

### 4.8 Generate security test cases

**POST** `/api/v1/tests/generate`

Content type: `application/json`

Request body: a JSON array of `EndpointSummary` objects (same shape as section 4.1).

Successful response: `200 OK`, a JSON array of `SecurityTestCase` objects.

Each test case contains:

| Field | Type |
|---|---|
| `testId` | string |
| `testType` | string |
| `identity` | string |
| `method` | string |
| `endpoint` | string |
| `targetResource` | string |
| `description` | string |
| `expectedStatus` | integer |
| `requestBody` | string or null |
| `precondition` | string or null |
| `expectedState` | string or null |

The first eight fields are also supported by a backward-compatible constructor that leaves the final three fields null.

### 4.9 Execute generated test cases

**POST** `/api/v1/tests/execute`

Content type: `application/json`

Request body: a JSON array of `SecurityTestCase` objects as described in section 4.8. A single execution batch is limited to 100 test cases, and test IDs must be unique.

Successful response: `200 OK`, a JSON array of `TestExecutionResult` objects.

Each result contains:

| Field | Type |
|---|---|
| `testId` | string |
| `identity` | string |
| `endpoint` | string |
| `expectedStatus` | integer |
| `actualStatus` | integer |
| `passed` | boolean |
| `responseBody` | string |
| `executedAt` | ISO-8601 timestamp |

If an individual test cannot obtain an HTTP response, the batch still returns a result for that test with `actualStatus: 0`, `passed: false`, and a generic execution-failure message in `responseBody`. This distinguishes a transport/execution failure from an HTTP response that violated the expected status. Other tests in the batch continue, and all results are eligible for history persistence.

### 4.10 Execute the stateful payment authorization scenario

**POST** `/api/v1/tests/execute/stateful`

Request body: none.

Successful response: `200 OK`, a `StatefulTestExecutionResult` object. The controller runs the unauthorized payment-approval workflow and returns the scenario outcome.

Response fields:

| Field | Type |
|---|---|
| `scenarioId` | string |
| `scenarioName` | string |
| `resourceId` | string |
| `initialState` | string |
| `finalState` | string |
| `expectedFinalState` | string |
| `invariantPreserved` | boolean |
| `passed` | boolean |
| `steps` | array of `TestExecutionResult` |
| `executedAt` | ISO-8601 timestamp |

The implemented scenario creates a payment, attempts an approval using the customer identity, then retrieves the payment to verify its state. The expected final state is `PENDING`.

### 4.11 Retrieve recent HTTP execution history

**GET** `/api/v1/tests/history`

Request body: none.

Successful response: `200 OK`, an array of persisted execution records containing the run ID, test ID/type, identity, endpoint, target resource, expected state (when applicable), expected and actual HTTP status, pass/fail result, response evidence, and execution timestamp. The endpoint returns at most the latest 200 records, ordered newest first.

### 4.12 Execute a configurable stateful workflow

**POST** `/api/v1/tests/execute/workflow`

Content type: `application/json`

A workflow may contain at most 50 action steps; the initial and final state reads are added automatically.

The request defines an identity, a state-read endpoint, a JSON Pointer to the state field, expected initial/final states, and an ordered list of HTTP steps.

```json
{
  "scenarioId": "WF-PAYMENT-CREATE-001",
  "scenarioName": "Customer creates a payment while account state remains active",
  "identity": "alice",
  "stateEndpoint": "/api/accounts/203",
  "stateJsonPointer": "/status",
  "expectedInitialState": "ACTIVE",
  "expectedFinalState": "ACTIVE",
  "steps": [
    {
      "testId": "WF-PAYMENT-CREATE-001-CREATE",
      "method": "POST",
      "endpoint": "/api/payments",
      "requestBody": "{\"amount\":250.00,\"currency\":\"INR\",\"beneficiaryReference\":\"API-SENTINEL-WORKFLOW\",\"sourceAccountId\":203}",
      "expectedStatus": 201,
      "description": "Alice creates a payment from her own active account"
    }
  ]
}
```

The service reads the resource state before the steps, executes each step in order using the configured identity credentials, then reads the state again. A failed initial or final state read, or an initial-state mismatch, is returned as an execution error. The result includes all HTTP step evidence and whether the expected final-state invariant was preserved. Every successful workflow execution is also persisted as one run in `/api/v1/tests/history`, including the initial and final state-verification requests and each action step.

### 4.13 Detect findings from a configurable workflow

**POST** `/api/v1/findings/detect/workflow`

Content type: `application/json`

Request body: the `WorkflowExecutionResult` returned by section 4.12.

Successful response: `200 OK`, a JSON array of business-logic findings. Findings are persisted before the response is returned. A finding is raised when a forbidden HTTP operation is accepted or the observed final state differs from the expected final state.

### 4.14 Detect findings from test execution

**POST** `/api/v1/findings/detect`

Content type: `application/json`

Request body:

```json
{
  "testCases": [],
  "executionResults": []
}
```

- `testCases`: array of `SecurityTestCase` objects (section 4.8)
- `executionResults`: array of `TestExecutionResult` objects (section 4.9)

Successful response: `200 OK`, a JSON array of detected `SecurityFinding` objects. The controller persists the returned findings before responding.

### 4.15 Detect findings from a stateful scenario

**POST** `/api/v1/findings/detect/stateful`

Content type: `application/json`

Request body: a `StatefulTestExecutionResult` object as described in section 4.10.

Successful response: `200 OK`, a JSON array of detected `SecurityFinding` objects. The controller persists the returned findings before responding.

### 4.16 Retrieve persisted findings

**GET** `/api/v1/findings`

Request body: none.

Successful response: `200 OK`, a JSON array of persisted `SecurityFindingEntity` objects.

### 4.17 Calculate research evaluation metrics

**POST** `/api/v1/research/metrics`

Content type: `application/json`

Request body contains paired Boolean labels. Each index represents the same ground-truth scenario and the corresponding scanner prediction.

```json
{
  "groundTruth": [true, true, false, false, true],
  "predictions": [true, false, false, true, true]
}
```

Successful response includes `truePositives`, `falsePositives`, `trueNegatives`, `falseNegatives`, `precision`, `recall`, `f1Score`, `accuracy`, and `falsePositiveRate`. Empty inputs, null labels and mismatched list lengths are rejected.

This endpoint calculates metrics only. Ground-truth labels must be established independently through manually reviewed benchmark scenarios; the endpoint does not generate or validate ground truth.


### 4.18 Compare completed research strategies

**POST** `/api/v1/research/metrics/compare`

Content type: `application/json`

Request body supplies one independently reviewed ground-truth list and one prediction list per completed strategy. All prediction lists must align positionally with the same ground-truth scenarios.

```json
{
  "groundTruth": [true, true, false, false],
  "predictionsByStrategy": {
    "RULE_BASED": [true, false, false, false],
    "GRAPH_GUIDED": [true, true, false, false]
  }
}
```

Successful response is a JSON object keyed by strategy name; each value contains the confusion-matrix counts, precision, recall, F1 score, accuracy, and false positive rate. This endpoint evaluates supplied predictions only. It does not execute strategies, create ground truth, or establish that one strategy is superior.

### 4.20 Bounded multi-hop graph path exploration

**POST** `/api/v1/graph/paths`

Request body:

```json
{
  "definition": {
    "identities": [],
    "roles": [],
    "resources": [],
    "identityRoles": [],
    "ownerships": [],
    "endpointAccesses": [],
    "endpointRoleRequirements": [],
    "endpoints": [],
    "workflowStates": [],
    "workflowTransitions": [],
    "endpointWorkflowPolicies": []
  },
  "sourceNodeId": "user-a",
  "targetNodeId": "document-2",
  "maxDepth": 5,
  "maxPaths": 25
}
```

The service builds the supplied validated graph and performs bounded breadth-first path exploration over directed relationships. It returns an array of path records containing `nodeIds`, `nodeNames`, `relationships`, and `hopCount`. Paths do not repeat nodes. `maxDepth` defaults to 5 and is constrained to 1–8; `maxPaths` defaults to 25 and is constrained to 1–100. An unknown source or target node is rejected. This endpoint enumerates graph paths; it does not itself execute HTTP requests or assert that a path is exploitable.

### 4.19 Persistent security projects, targets, and graph snapshots

Projects persist a reusable security graph definition and optional target base URL. Credentials are deliberately not stored in project records.

**POST** `/api/v1/projects` — create a project (returns `201 Created`).

**GET** `/api/v1/projects` — list projects ordered by most recently updated.

**GET** `/api/v1/projects/{id}` — retrieve a project and its saved graph definition.

**PUT** `/api/v1/projects/{id}` — replace project metadata, target URL, and graph definition.

**DELETE** `/api/v1/projects/{id}` — delete a project (returns `204 No Content`).

Request body for create/update:

```json
{
  "name": "Sentinel Bank authorization model",
  "description": "Local synthetic benchmark",
  "targetBaseUrl": "http://127.0.0.1:8081",
  "graphDefinition": {
    "identities": [],
    "roles": [],
    "resources": [],
    "identityRoles": [],
    "ownerships": [],
    "endpointAccesses": [],
    "endpointRoleRequirements": [],
    "endpoints": [],
    "workflowStates": [],
    "workflowTransitions": [],
    "endpointWorkflowPolicies": []
  }
}
```

The graph definition is validated by the same configurable graph builder before persistence. Target URLs must be HTTP(S), include a host, and exclude embedded credentials, query strings, and fragments. Project target URLs are configuration metadata; they do not override the scanner's independently enforced host allowlist or execution target setting. Missing project IDs return 404.

### 4.21 Repeated strategy-generation experiments

**POST** `/api/v1/research/experiments/generation`

Runs repeated *generation-only* trials for the supplied graph definition. It does not execute HTTP requests or establish vulnerability-detection accuracy.

Request body:

```json
{
  "name": "Strategy generation comparison",
  "definition": {
    "identities": [],
    "roles": [],
    "resources": [],
    "identityRoles": [],
    "ownerships": [],
    "endpointAccesses": [],
    "endpointRoleRequirements": [],
    "endpoints": [],
    "workflowStates": [],
    "workflowTransitions": [],
    "endpointWorkflowPolicies": []
  },
  "strategies": ["RULE_BASED", "GRAPH_GUIDED", "HYBRID"],
  "repetitions": 5,
  "randomSeed": 20261226
}
```

The repetition count defaults to 5 and is limited to 1–30. Strategy execution order is shuffled independently for each repetition using the recorded seed. The result includes the experiment ID, seed, trial order, per-strategy total and mean generated test counts, mean generation time, standard deviation, and min/max generation time. The experiment request and result are persisted in `generation_experiments`.

**GET** `/api/v1/research/experiments` lists saved experiments, newest first.

**GET** `/api/v1/research/experiments/{id}` retrieves one saved experiment.\n\n**GET** `/api/v1/research/experiments/{id}/export` downloads a CSV containing one row per trial, including strategy, repetition, randomized execution order, generated test count, and generation time in milliseconds.

These measurements describe test-generation runtime only. They do not reset a target, execute generated HTTP requests, measure detector precision/recall, or substitute for controlled vulnerability-detection trials. JVM warm-up, host load, and runtime noise must be considered when interpreting timing results.

\n## 5. Sentinel Bank benchmark API

Sentinel Bank is the target application that the scanner exercises. Its routes are not scanner-management endpoints. The stateful workflow currently uses these target operations:

| Method | Path | Role in the workflow |
|---|---|---|
| `POST` | `/api/payments` | Create a payment fixture |
| `POST` | `/api/payments/{paymentId}/approve` | Attempt payment approval |
| `GET` | `/api/payments/{paymentId}` | Read payment state after the approval attempt |

The stateful test sends a payment creation body containing `amount`, `currency`, `beneficiaryReference` and `sourceAccountId`. It expects creation to return HTTP `201`, the initial payment state to be `PENDING`, and an unauthorized customer approval to be rejected with HTTP `403`. It then verifies that the payment remains `PENDING`.

The benchmark application's authorization mode is configurable. Run security tests only against an instance you own or are explicitly authorized to assess.

## 6. Authentication and authorization boundaries

The scanner backend's controller contracts listed above do not define the planned platform-user login, refresh-token, logout, project-membership or role-management API described in earlier drafts of this document. Those routes and their bearer-token behavior are not documented here as implemented features.

The benchmark target has its own test identities and authorization behavior. Do not confuse benchmark identity credentials with scanner-platform user authentication.

The scanner's HTTP executor accepts only exact hosts listed in `sentinel.target.allowed-hosts`. Loopback development targets may use HTTP; non-loopback targets must use HTTPS because Basic Authentication credentials are sent with requests. Endpoint paths are constrained to the configured target origin. Add remote hosts only for targets you own or are explicitly authorized to assess.

## 7. Error handling and status codes

The specification upload controller returns:
- `400` for an empty upload or an invalid specification
- `500` when the uploaded file cannot be read

The test execution exception handler also returns:
- `400` with `status: INVALID_REQUEST` and a `reason` for `IllegalArgumentException`
- `409` with `status: BLOCKED` when required benchmark credentials are not configured
- `500` with a generic `ERROR` response for other `IllegalStateException` execution failures

Successful controller responses return their DTO/list values directly. A universal response envelope, trace ID format, and generic pagination contract are not implemented.

## 8. Implementation status

This document is intentionally limited to the implemented controller surface described above. Features such as platform-user authentication, project membership management, refresh-token rotation, generic pagination, adaptive graph prioritization, and a universal response envelope are not implemented.

When an endpoint changes, update this document alongside its controller/DTO changes and corresponding tests.
