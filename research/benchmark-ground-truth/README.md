# API Sentinel benchmark ground truth

## Purpose

This directory stores manually reviewed benchmark labels used to evaluate API Sentinel.
Ground-truth labels are independent of detector output. Do not create labels by copying
the detector's prediction; each scenario must be reviewed against the target API's
authorization policy and observed behavior.

## Scenario record format

Use one JSON object per line (JSONL). Keep stable scenario IDs across detector versions.

```json
{
  "scenarioId": "BOLA-ACCOUNT-001",
  "vulnerabilityClass": "BOLA",
  "endpoint": "GET /api/accounts/{accountId}",
  "actingIdentity": "sentinel_alice",
  "resourceOwner": "sentinel_bob",
  "resourceId": "204",
  "expectedAuthorization": "DENY",
  "expectedHttpStatus": [403, 404],
  "groundTruthVulnerable": true,
  "evidence": "A non-owner identity must not read the resource.",
  "reviewStatus": "reviewed"
}
```

The example describes a policy expectation, not a measured result. Before using a record
in an experiment, execute the scenario against a controlled benchmark version, inspect
the response and relevant state, and record the observed evidence separately.

## Labeling rules

- **BOLA positive:** an identity that does not own or otherwise have access to a resource
  can read or modify that resource contrary to the declared policy.
- **BOLA negative:** the same cross-identity attempt is denied and no unauthorized state
  change occurs.
- **BFLA positive:** an identity without the required function-level role can execute
  a privileged operation contrary to policy.
- **BFLA negative:** the operation is denied and the protected state remains unchanged.
- **Business-logic positive:** a forbidden workflow transition or invariant violation is
  accepted (for example, an invalid state transition).
- **Business-logic negative:** the invalid transition is rejected and state remains valid.

A status code alone is not sufficient evidence for a state-changing operation. Verify the
resulting resource state and, where available, the event/audit record. For read access,
record the response body classification and confirm that it contains the protected
resource rather than a generic error payload.

## Required metadata for each reviewed scenario

Record scenario ID, target build/commit, endpoint and method, acting identity, resource
owner, precondition, request payload (with secrets removed), expected policy decision,
observed HTTP status, observed state before and after, vulnerability label, evidence,
reviewer, and review date.

## Experiment hygiene

- Run against an isolated synthetic target only.
- Reset database state before each independent trial.
- Keep test identities and resource ownership fixed within a comparison.
- Use identical target builds, credentials, timeouts and request budgets across methods.
- Preserve raw execution output and label files with a checksum.
- Report timeouts and execution errors separately; do not silently label them as secure.
- Publish TP, FP, TN, FN, precision, recall, F1 and accuracy with the scenario count.
- Keep unreviewed scenarios out of the primary metric calculation.

## Current status

This file defines the benchmark labeling protocol. It does not claim that a complete,
reviewed ground-truth dataset or comparative experiment results already exist. Populate
the dataset only after the scenarios have been independently validated.
