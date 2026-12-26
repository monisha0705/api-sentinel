import { useEffect, useState } from 'react'
import {
  Play, Loader2, CheckCircle2, XCircle, AlertCircle,
  ShieldCheck, Workflow, AlertTriangle,
} from 'lucide-react'
import api from './api/client'
import type { EndpointSummary } from './SpecificationsPage'

interface SecurityTestCase {
  testId: string
  testType: string
  identity: string
  method: string
  endpoint: string
  targetResource: string
  description: string
  expectedStatus: number
  precondition?: string | null
  requestBody?: string | null
}

interface PrioritizedTestCase {
  priorityRank: number
  priorityScore: number
  rationale: string
  testCase: SecurityTestCase
}

interface StrategyGenerationResult {
  strategy: string
  generatedTestCount: number
  generationTimeMillis: number
  testCases: SecurityTestCase[]
}

interface StrategyExecutionResult {
  strategy: string
  generatedTestCount: number
  generationTimeMillis: number
  executionTimeMillis: number
  executedTestCount: number
  passedTestCount: number
  executionResults: TestExecutionResult[]
  findings: SecurityFinding[]
}

interface TestExecutionResult {
  testId: string
  identity: string
  endpoint: string
  expectedStatus: number
  actualStatus: number
  passed: boolean
  responseBody: string
  executedAt: string
}
interface ExecutionHistoryItem {
  id: number
  runId: string
  testId: string
  testType: string
  identity: string
  endpoint: string
  expectedStatus: number
  actualStatus: number
  expectedState?: string | null
  passed: boolean
  executedAt: string
}

interface GenericWorkflowResult {
  scenarioId: string
  scenarioName: string
  identity: string
  initialState: string
  finalState: string
  expectedFinalState: string
  invariantPreserved: boolean
  passed: boolean
  steps: TestExecutionResult[]
  executedAt: string
}

interface StatefulResult {
  scenarioId: string
  scenarioName: string
  resourceId: string
  initialState: string
  finalState: string
  expectedFinalState: string
  invariantPreserved: boolean
  passed: boolean
  steps: TestExecutionResult[]
  executedAt: string
}

interface SecurityFinding {
  findingId: string
  vulnerabilityType: string
  severity: string
  identity: string
  endpoint: string
  targetResource: string
  description: string
  expectedStatus: number
  actualStatus: number
  evidence: string
  detectedAt: string
}
interface TestRunsPageProps {
  endpoints: EndpointSummary[]
}

interface ApiErrorPayload {
  status?: string
  reason?: string
  message?: string
}

function getRequestErrorMessage(error: unknown, fallback: string): string {
  if (typeof error === 'object' && error !== null && 'response' in error) {
    const data = (error as {
      response?: { data?: ApiErrorPayload }
    }).response?.data

    if (data?.status === 'BLOCKED') {
      return `Execution blocked: ${data.reason ?? 'Required benchmark credentials are not configured.'}`
    }
    if (data?.message) return data.message
    if (data?.reason) return data.reason
  }

  if (error instanceof Error && error.message) {
    return `${fallback} (${error.message})`
  }
 return fallback
}

function TestRunsPage({ endpoints }: TestRunsPageProps) {
  const [testCases, setTestCases] = useState<SecurityTestCase[]>([])
  const [prioritizedTests, setPrioritizedTests] = useState<PrioritizedTestCase[]>([])
  const [prioritizing, setPrioritizing] = useState(false)
  const [results, setResults] = useState<TestExecutionResult[]>([])
  const [statefulResult, setStatefulResult] = useState<StatefulResult | null>(null)
  const [statefulFindings, setStatefulFindings] = useState<SecurityFinding[]>([])
  const [loading, setLoading] = useState(false)
  const [executing, setExecuting] = useState(false)
  const [statefulExecuting, setStatefulExecuting] = useState(false)
  const [error, setError] = useState('')
  const [successMessage, setSuccessMessage] = useState('')
  const [history, setHistory] = useState<ExecutionHistoryItem[]>([])
  const [workflowScenario, setWorkflowScenario] = useState(JSON.stringify({
    scenarioId: 'WF-PAYMENT-CREATE-001',
    scenarioName: 'Customer creates a payment while account state remains active',
    identity: 'alice',
    stateEndpoint: '/api/accounts/203',
    stateJsonPointer: '/status',
    expectedInitialState: 'ACTIVE',
    expectedFinalState: 'ACTIVE',
    steps: [{
      testId: 'WF-PAYMENT-CREATE-001-CREATE',
      method: 'POST',
      endpoint: '/api/payments',
      requestBody: JSON.stringify({
        amount: 250.00,
        currency: 'INR',
        beneficiaryReference: 'API-SENTINEL-WORKFLOW',
        sourceAccountId: 203,
      }),
      expectedStatus: 201,
      description: 'Alice creates a payment from her own active account',
    }],
  }, null, 2))
  const [genericWorkflowResult, setGenericWorkflowResult] = useState<GenericWorkflowResult | null>(null)
  const [genericWorkflowFindings, setGenericWorkflowFindings] = useState<SecurityFinding[]>([])
  const [strategyResults, setStrategyResults] = useState<StrategyGenerationResult[]>([])
  const [strategyExecutionResults, setStrategyExecutionResults] = useState<StrategyExecutionResult[]>([])
  const [strategyExecuting, setStrategyExecuting] = useState(false)
  const [customDefinition, setCustomDefinition] = useState(JSON.stringify({

  identities: [
    { id: 'alice', name: 'Alice', description: 'Customer benchmark identity' },
    { id: 'bob', name: 'Bob', description: 'Customer benchmark identity' },
    { id: 'admin', name: 'Administrator', description: 'Privileged benchmark identity' },
  ],
  roles: [
    { id: 'customer', name: 'CUSTOMER', description: 'Customer role' },
    { id: 'administrator', name: 'ADMIN', description: 'Administrator role' },
  ],
  resources: [
    { id: 'account-203', name: 'Alice account 203', description: 'Synthetic account owned by Alice' },
    { id: 'account-204', name: 'Bob account 204', description: 'Synthetic account owned by Bob' },
    { id: 'payments', name: 'Payments', description: 'Payment resources used for approval authorization checks' },
  ],
  identityRoles: [
    { identityId: 'alice', roleId: 'customer' },
    { identityId: 'bob', roleId: 'customer' },
    { identityId: 'admin', roleId: 'administrator' },
  ],
  ownerships: [
    { identityId: 'alice', resourceId: 'account-203' },
    { identityId: 'bob', resourceId: 'account-204' },
  ],
  endpointAccesses: [
    { endpointId: 'GET:/api/accounts/{id}', resourceId: 'account-203' },
    { endpointId: 'GET:/api/accounts/{id}', resourceId: 'account-204' },
    { endpointId: 'POST:/api/payments/{id}/approve', resourceId: 'payments' },
  ],
  endpointRoleRequirements: [
    { endpointId: 'POST:/api/payments/{id}/approve', roleId: 'administrator' },
  ],
  endpoints: [
    { path: '/api/accounts/{id}', method: 'GET', operationId: 'getAccountById', summary: 'Get account by ID', tags: ['accounts'], parameterCount: 1, requestBodyRequired: false },
    { path: '/api/payments/{id}/approve', method: 'POST', operationId: 'approvePayment', summary: 'Approve payment', tags: ['payments'], parameterCount: 1, requestBodyRequired: false },
  ],
  workflowStates: [
    { id: 'pending', name: 'PENDING', description: 'Payment awaiting approval' },
    { id: 'approved', name: 'APPROVED', description: 'Payment approved by an administrator' },
  ],
  workflowTransitions: [
    { fromStateId: 'pending', toStateId: 'approved' },
  ],
  endpointWorkflowPolicies: [
    { endpointId: 'POST:/api/payments/{id}/approve', requiredStateId: 'pending', resultingStateId: 'approved' },
  ],

  }, null, 2))

  useEffect(() => {
    api.get<ExecutionHistoryItem[]>('/tests/history')
      .then(response => setHistory(response.data))
      .catch(() => setError('Unable to load recent execution history.'))
  }, [])

  const approvalStep = statefulResult?.steps.find(
    (step) => step.testId === 'BL-001-APPROVE'
  )
  const statefulViolationConfirmed = Boolean(
    statefulResult &&
    (statefulResult.finalState !== statefulResult.expectedFinalState ||
      (approvalStep && approvalStep.actualStatus >= 200 && approvalStep.actualStatus < 300))
  )

  const generateTests = async () => {
    if (endpoints.length === 0) {
      setError('Upload an OpenAPI specification first.')
      return
    }
try {
      setLoading(true)
      setError('')
      setSuccessMessage('')
      setResults([])
      setStatefulResult(null)
      setStatefulFindings([])

      const response = await api.post<SecurityTestCase[]>('/tests/generate', endpoints)
      setTestCases(response.data)
      setPrioritizedTests([])
      setSuccessMessage(`${response.data.length} security test cases generated.`)
    } catch (err) {
      console.error('Test generation failed:', err)
      setError(getRequestErrorMessage(err, 'Unable to generate tests. Check the backend connection.'))
    } finally {
      setLoading(false)
    }
  }

  const generateStrategySets = async () => {
    try {
      setLoading(true)
      setError('')
      setStrategyResults([])
      const definition = JSON.parse(customDefinition)
      const response = await api.post<StrategyGenerationResult[]>('/tests/generate/strategies', {
        definition,
        strategies: ['RULE_BASED', 'GRAPH_GUIDED', 'HYBRID'],
      })
      setStrategyResults(response.data)
      setSuccessMessage('Strategy generation comparison completed. These are generated test sets, not detection metrics.')
    } catch (err) {
      setError(err instanceof SyntaxError
        ? 'The security model must be valid JSON.'
        : getRequestErrorMessage(err, 'Unable to compare test generation strategies.'))
    } finally {
      setLoading(false)
    }
  }

  const executeStrategySets = async () => {
    const approved = window.confirm(
      'This will send every generated RULE_BASED, GRAPH_GUIDED, and HYBRID request to the configured target. Some requests may change target state. Continue only if you own or are authorized to test this target.'
    )
    if (!approved) return

    try {
      setStrategyExecuting(true)
      setError('')
      setStrategyExecutionResults([])
      const definition = JSON.parse(customDefinition)
      const response = await api.post<StrategyExecutionResult[]>('/tests/execute/strategies', {
        definition,
        strategies: ['RULE_BASED', 'GRAPH_GUIDED', 'HYBRID'],
      })
      setStrategyExecutionResults(response.data)
      const historyResponse = await api.get<ExecutionHistoryItem[]>('/tests/history')
      setHistory(historyResponse.data)
      const totalFindings = response.data.reduce((sum, item) => sum + item.findings.length, 0)
      const totalExecuted = response.data.reduce((sum, item) => sum + item.executedTestCount, 0)
      const totalPassed = response.data.reduce((sum, item) => sum + item.passedTestCount, 0)
      setSuccessMessage(`Strategy execution finished: ${totalPassed}/${totalExecuted} requests matched their expected status; ${totalFindings} finding(s) detected and persisted across the strategy runs.`)
    } catch (err) {
      setError(err instanceof SyntaxError
        ? 'The security model must be valid JSON.'
        : getRequestErrorMessage(err, 'Unable to execute strategy test sets.'))
    } finally {
      setStrategyExecuting(false)
    }
  }

  const generateConfigurableTests = async () => {
    try {
      setLoading(true)
      setError('')
      setSuccessMessage('')
      setResults([])
      setStatefulResult(null)
      setStatefulFindings([])
      const definition = JSON.parse(customDefinition)
      const response = await api.post<SecurityTestCase[]>(
        '/tests/generate/configurable',
        definition,
      )
      setTestCases(response.data)
      setPrioritizedTests([])
      setSuccessMessage(`${response.data.length} configurable security test cases generated.`)
    } catch (err) {
      setError(err instanceof SyntaxError
        ? 'The security model must be valid JSON.'
        : getRequestErrorMessage(err, 'Unable to generate tests from the configurable security model.'))
    } finally {
      setLoading(false)
    }
  }

  const prioritizeTests = async () => {
    if (testCases.length === 0) {
      setError('Generate security test cases before prioritizing them.')
      return
    }
    try {
      setPrioritizing(true)
      setError('')
      const response = await api.post<PrioritizedTestCase[]>('/tests/prioritize', testCases)
      setPrioritizedTests(response.data)
    } catch (err) {
      setError(getRequestErrorMessage(err, 'Unable to prioritize generated test cases.'))
    } finally {
      setPrioritizing(false)
    }
  }

  const executeTests = async () => {
    if (testCases.length === 0) {
      setError('Generate security tests first.')
      return
    }

    try {
      setExecuting(true)
      setError('')
      setSuccessMessage('')
      setResults([])

 const response = await api.post<TestExecutionResult[]>('/tests/execute', testCases)
      setResults(response.data)
      const historyResponse = await api.get<ExecutionHistoryItem[]>('/tests/history')
      setHistory(historyResponse.data)

      const findingsResponse = await api.post<SecurityFinding[]>('/findings/detect', {
        testCases,
        executionResults: response.data,
      })

      setSuccessMessage(
        `${response.data.length} tests executed. ${findingsResponse.data.length} findings detected and persisted.`,
      )
    } catch (err) {
      console.error('Test execution failed:', err)
      setError(getRequestErrorMessage(
        err,
        'Unable to execute tests or persist findings. Check the backend and Sentinel Bank.',
      ))
    } finally {
      setExecuting(false)
    }
  }

  const executeGenericWorkflow = async () => {
    try {
      setStatefulExecuting(true)
      setError('')
      setSuccessMessage('')
      setGenericWorkflowResult(null)
      setGenericWorkflowFindings([])
      const scenario = JSON.parse(workflowScenario)
      const response = await api.post<GenericWorkflowResult>('/tests/execute/workflow', scenario)
      setGenericWorkflowResult(response.data)
      const findingResponse = await api.post<SecurityFinding[]>('/findings/detect/workflow', response.data)
      setGenericWorkflowFindings(findingResponse.data)
      setSuccessMessage(findingResponse.data.length > 0
        ? `${findingResponse.data.length} generic workflow finding(s) detected and persisted.`
        : 'Generic workflow completed. No business-logic invariant violation was detected.')
    } catch (err) {
      setError(err instanceof SyntaxError
        ? 'The workflow scenario must be valid JSON.'
        : getRequestErrorMessage(err, 'Unable to execute the generic workflow scenario.'))
    } finally {
      setStatefulExecuting(false)
    }
  }

  const executeStatefulTest = async () => {
    try {
      setStatefulExecuting(true)
      setError('')
      setSuccessMessage('')
      setStatefulResult(null)
      setStatefulFindings([])

 const response = await api.post<StatefulResult>('/tests/execute/stateful')
      setStatefulResult(response.data)

      const findingsResponse = await api.post<SecurityFinding[]>(
        '/findings/detect/stateful',
        response.data,
      )
      setStatefulFindings(findingsResponse.data)

      setSuccessMessage(
        findingsResponse.data.length > 0
          ? `${findingsResponse.data.length} business-logic finding(s) detected and persisted.`
          : 'Stateful test completed. No business-logic vulnerability was detected.',
      )
    } catch (err) {
      console.error('Stateful execution or finding persistence failed:', err)
      setError(getRequestErrorMessage(
        err,
        'Unable to complete the stateful test or confirm finding persistence.',
      ))
    } finally {
      setStatefulExecuting(false)
    }
  }
 return (
    <div className="space-y-6">
      <div className="flex flex-wrap items-center justify-between gap-4">
        <div>
          <h1 className="text-2xl font-bold text-white">Security Test Runs</h1>
          <p className="mt-1 text-slate-400">
            Generate and execute graph-guided authorization and business-logic tests.
          </p>
        </div>
        <div className="flex flex-wrap gap-3">
          <button onClick={generateTests} disabled={loading || endpoints.length === 0}
            className="flex items-center gap-2 rounded-lg bg-violet-600 px-4 py-2 text-white hover:bg-violet-500 disabled:opacity-50">
            {loading ? <Loader2 className="animate-spin" size={18} /> : <ShieldCheck size={18} />}
            {loading ? 'Generating...' : 'Generate Tests'}
          </button>
          <button onClick={executeTests} disabled={executing || testCases.length === 0}
            className="flex items-center gap-2 rounded-lg bg-blue-600 px-4 py-2 text-white hover:bg-blue-500 disabled:opacity-50">
            {executing ? <Loader2 className="animate-spin" size={18} /> : <Play size={18} />}
            {executing ? 'Executing...' : 'Execute Tests'}
          </button>
          <button onClick={prioritizeTests} disabled={prioritizing || testCases.length === 0}
            className="flex items-center gap-2 rounded-lg border border-amber-500/40 px-4 py-2 text-amber-300 hover:bg-amber-500/10 disabled:opacity-50">
            {prioritizing ? <Loader2 className="animate-spin" size={18} /> : <AlertTriangle size={18} />}
            {prioritizing ? 'Prioritizing...' : 'Prioritize Tests'}
          </button>
          <button onClick={executeStatefulTest} disabled={statefulExecuting}
            className="flex items-center gap-2 rounded-lg bg-emerald-600 px-4 py-2 text-white hover:bg-emerald-500 disabled:opacity-50">
            {statefulExecuting ? <Loader2 className="animate-spin" size={18} /> : <Workflow size={18} />}
            {statefulExecuting ? 'Running...' : 'Run Stateful Test'}
          </button>
        </div>
      </div>
 <section className="rounded-xl border border-white/10 bg-[#111116] p-6">
        <h2 className="font-semibold text-white">Generate from a configurable security model</h2>
        <p className="mt-2 text-sm text-gray-400">Define identities, roles, resources, ownership and endpoint policies. Configure matching target credentials before execution.</p>
        <textarea value={customDefinition} onChange={(event) => setCustomDefinition(event.target.value)} rows={16} spellCheck={false} aria-label="Configurable test generation JSON" className="mt-4 w-full rounded-lg border border-white/10 bg-black/30 p-3 font-mono text-xs text-gray-200 outline-none focus:border-violet-500" />
        <button onClick={generateConfigurableTests} disabled={loading} className="mt-3 rounded-lg border border-violet-500/40 px-4 py-2 text-sm text-violet-300 hover:bg-violet-500/10 disabled:opacity-50">Generate From Custom Model</button>
        <button onClick={generateStrategySets} disabled={loading}
          className="ml-3 mt-3 rounded-lg border border-blue-500/40 px-4 py-2 text-sm text-blue-300 hover:bg-blue-500/10 disabled:opacity-50">
          Compare Generation Strategies
        </button>
        <button onClick={executeStrategySets} disabled={strategyExecuting || loading}
          className="ml-3 mt-3 rounded-lg border border-amber-500/40 px-4 py-2 text-sm text-amber-300 hover:bg-amber-500/10 disabled:opacity-50">
          {strategyExecuting ? 'Executing strategies...' : 'Execute All Strategies'}
        </button>
        <p className="mt-2 text-xs text-amber-300/80">
          Execution sends the generated HTTP requests to your configured, allowlisted target. Review the model and possible state-changing operations before running.
        </p>
        {strategyResults.length > 0 && (
          <div className="mt-5 grid gap-3 md:grid-cols-3">
            {strategyResults.map(result => (
              <div key={result.strategy} className="rounded-lg border border-white/10 p-4">
                <p className="font-semibold text-white">{result.strategy.replace('_', ' ')}</p>
                <p className="mt-2 text-2xl font-semibold text-violet-300">{result.generatedTestCount}</p>
                <p className="text-xs text-gray-500">generated tests</p>
                <p className="mt-2 text-xs text-gray-400">{result.generationTimeMillis} ms</p>
              </div>
            ))}
          </div>
        )}
        {strategyExecutionResults.length > 0 && (
          <div className="mt-5 space-y-3">
            <h3 className="text-sm font-semibold text-white">Strategy execution results</h3>
            {strategyExecutionResults.map(result => (
              <div key={result.strategy} className="rounded-lg border border-white/10 p-4">
                <div className="flex flex-wrap items-center justify-between gap-2">
                  <span className="font-semibold text-white">{result.strategy.replace('_', ' ')}</span>
                  <span className={result.passedTestCount === result.executedTestCount ? 'text-sm text-emerald-400' : 'text-sm text-amber-300'}>
                    {result.passedTestCount}/{result.executedTestCount} expected responses
                  </span>
                </div>
                <p className="mt-2 text-xs text-gray-500">
                  Generated {result.generatedTestCount} · Executed {result.executedTestCount} · Generation {result.generationTimeMillis} ms · Execution {result.executionTimeMillis} ms · Findings {result.findings.length}
                </p>
                <details className="mt-3">
                  <summary className="cursor-pointer text-xs text-violet-300">
                    View {result.executionResults.length} request results
                  </summary>
                  <div className="mt-2 space-y-2">
                    {result.executionResults.map(execution => (
                      <div key={execution.testId} className="rounded-md bg-black/20 p-2 text-xs">
                        <div className="flex flex-wrap items-center justify-between gap-2">
                          <span className="font-medium text-gray-200">{execution.testId}</span>
                          <span className={execution.passed ? 'text-emerald-400' : 'text-amber-300'}>
                            {execution.passed ? 'Passed' : 'Not passed'}
                          </span>
                        </div>
                        <p className="mt-1 break-all text-gray-400">
                          {execution.identity} · {execution.endpoint}
                        </p>
                        <p className="mt-1 text-gray-500">
                          Expected {execution.expectedStatus} · Actual {execution.actualStatus === 0 ? 'No HTTP response' : execution.actualStatus}
                        </p>
                      </div>
                    ))}
                  </div>
                </details>
                {result.findings.map(finding => (
                  <p key={finding.findingId} className="mt-2 text-xs text-red-300">
                    {finding.vulnerabilityType}: {finding.description}
                  </p>
                ))}
              </div>
            ))}
          </div>
        )}
      </section>

 {error && (
        <div role="alert" className="flex items-start gap-2 rounded-lg bg-red-950 p-3 text-red-300">
          <AlertCircle className="mt-0.5 shrink-0" size={18} />
          <span>{error}</span>
        </div>
      )}
      {successMessage && (
        <div role="status" className="flex items-start gap-2 rounded-lg bg-emerald-950 p-3 text-emerald-300">
          <CheckCircle2 className="mt-0.5 shrink-0" size={18} />
          <span>{successMessage}</span>
        </div>
      )}

      <div className="grid gap-4 sm:grid-cols-3">
        <div className="rounded-xl border border-white/10 bg-[#111116] p-5">
          <p className="text-sm text-gray-400">Generated tests</p>
          <p className="mt-2 text-3xl font-semibold text-white">{testCases.length}</p>
        </div>
        <div className="rounded-xl border border-white/10 bg-[#111116] p-5">
          <p className="text-sm text-gray-400">Executed tests</p>
          <p className="mt-2 text-3xl font-semibold text-white">{results.length}</p>
        </div>
        <div className="rounded-xl border border-white/10 bg-[#111116] p-5">
          <p className="text-sm text-gray-400">Passed tests</p>
          <p className="mt-2 text-3xl font-semibold text-emerald-400">
            {results.filter((result) => result.passed).length}
          </p>
        </div>
      </div>
<section className="rounded-xl border border-white/10 bg-[#111116] p-6">
      {prioritizedTests.length > 0 && (
        <section className="rounded-xl border border-white/10 bg-[#111116] p-6">
          <h2 className="font-semibold text-white">Prioritized test execution order</h2>
          <p className="mt-1 text-xs text-gray-500">
            Deterministic heuristic scores for triage only; they are not probabilities or measured vulnerability likelihoods.
          </p>
          <div className="mt-4 space-y-2">
            {prioritizedTests.map(item => (
              <div key={item.testCase.testId} className="flex flex-wrap items-start justify-between gap-3 rounded-lg border border-white/10 p-3">
                <div className="min-w-0">
                  <p className="text-sm font-medium text-white">#{item.priorityRank} · {item.testCase.testId}</p>
                  <p className="mt-1 break-all text-xs text-gray-400">{item.testCase.method} {item.testCase.endpoint}</p>
                  <p className="mt-1 text-xs text-gray-500">{item.rationale}</p>
                </div>
                <span className="shrink-0 text-sm font-semibold text-amber-300">Score {item.priorityScore}/100</span>
              </div>
            ))}
          </div>
        </section>
      )}

        <h2 className="font-semibold text-white">Generated test cases</h2>
        {testCases.length === 0 ? (
          <p className="mt-4 text-sm text-gray-500">
            No tests generated yet. Upload an OpenAPI specification and click Generate Tests.
          </p>
        ) : (
          <div className="mt-4 space-y-3">
            {testCases.map((test) => (
              <div key={test.testId} className="rounded-lg border border-white/10 p-4">
                <div className="flex flex-wrap justify-between gap-2">
                  <span className="font-medium text-white">{test.testId}</span>
                  <span className="text-xs text-violet-400">{test.testType}</span>
                </div>
                <p className="mt-2 text-sm text-gray-300">
                  {test.identity} → {test.method} {test.endpoint}
                </p>
                <p className="mt-1 text-xs text-gray-500">Target: {test.targetResource}</p>
                <p className="mt-2 text-xs text-gray-400">{test.description}</p>
                <p className="mt-2 text-xs text-gray-400">
                  Expected HTTP status: {test.expectedStatus}
                </p>
                {test.precondition && <p className="mt-1 text-xs text-amber-400">Precondition: {test.precondition}</p>}
              </div>
            ))}
          </div>
        )}
      </section>
<section className="rounded-xl border border-white/10 bg-[#111116] p-6">
        <div className="flex items-center gap-2">
          <Workflow className="text-violet-400" size={20} />
          <h2 className="font-semibold text-white">Configurable workflow testing</h2>
        </div>
        <p className="mt-2 text-sm text-gray-400">
          Execute an operator-defined sequence, read resource state before and after it, and check the expected final-state invariant. Configure identity credentials and the target host first.
        </p>
        <textarea value={workflowScenario} onChange={event => setWorkflowScenario(event.target.value)}
          rows={14} spellCheck={false} aria-label="Workflow scenario JSON"
          className="mt-4 w-full rounded-lg border border-white/10 bg-black/30 p-3 font-mono text-xs text-gray-200 outline-none focus:border-violet-500" />
        <button onClick={executeGenericWorkflow} disabled={statefulExecuting}
          className="mt-3 rounded-lg border border-violet-500/40 px-4 py-2 text-sm text-violet-300 hover:bg-violet-500/10 disabled:opacity-50">
          Execute Configurable Workflow
        </button>
        {genericWorkflowResult && (
          <div className="mt-5 rounded-lg border border-white/10 p-4">
            <div className="flex flex-wrap items-center justify-between gap-3">
              <p className="font-medium text-white">{genericWorkflowResult.scenarioName}</p>
              <span className={genericWorkflowResult.invariantPreserved ? 'text-emerald-400' : 'text-red-400'}>
                {genericWorkflowResult.invariantPreserved ? 'Invariant preserved' : 'Invariant violated'}
              </span>
            </div>
            <p className="mt-2 text-sm text-gray-400">
              Initial: {genericWorkflowResult.initialState} · Final: {genericWorkflowResult.finalState} · Expected: {genericWorkflowResult.expectedFinalState}
            </p>
            <p className="mt-2 text-xs text-gray-500">{genericWorkflowResult.steps.length} HTTP steps executed</p>
            {genericWorkflowFindings.map(finding => (
              <p key={finding.findingId} className="mt-3 text-sm text-red-300">{finding.findingId}: {finding.description}</p>
            ))}
          </div>
        )}
      </section>

<section className="rounded-xl border border-white/10 bg-[#111116] p-6">
        <div className="flex items-center gap-2">
          <Workflow className="text-emerald-400" size={20} />
          <h2 className="font-semibold text-white">Stateful Business Logic Testing</h2>
        </div>
        <p className="mt-2 text-sm text-gray-400">
          Tests multi-step payment workflows and validates security invariants against the actual resource state.
        </p>

        {!statefulResult ? (
          <div className="mt-5 rounded-lg border border-dashed border-white/10 p-5 text-center">
            <p className="text-sm text-gray-500">No stateful execution results yet.</p>
            <p className="mt-1 text-xs text-gray-600">Run BL-001 to test unauthorized payment approval.</p>
          </div>
        ) : (
          <div className="mt-5 space-y-5">
            <div className="flex flex-wrap items-center justify-between gap-3">
              <div>
                <p className="font-semibold text-white">
                  {statefulResult.scenarioId} — {statefulResult.scenarioName}
                </p>
                <p className="mt-1 text-xs text-gray-500">Resource ID: {statefulResult.resourceId}</p>
              </div>
              {statefulResult.passed ? (
                <span className="flex items-center gap-2 rounded-lg bg-emerald-950 px-3 py-2 text-sm text-emerald-400">
                  <CheckCircle2 size={17} /> Security Test Passed
                </span>
              ) : (
                <span className="flex items-center gap-2 rounded-lg bg-red-950 px-3 py-2 text-sm text-red-400">
                  <AlertTriangle size={17} /> Security Test Failed
 </span>
              )}
            </div>

            <div className="grid gap-3 sm:grid-cols-3">
              <div className="rounded-lg border border-white/10 p-4">
                <p className="text-xs text-gray-500">Initial state</p>
                <p className="mt-2 font-semibold text-white">{statefulResult.initialState}</p>
              </div>
              <div className="rounded-lg border border-white/10 p-4">
                <p className="text-xs text-gray-500">Final state</p>
                <p className={`mt-2 font-semibold ${statefulResult.invariantPreserved ? 'text-emerald-400' : 'text-red-400'}`}>
                  {statefulResult.finalState}
                </p>
              </div>
              <div className="rounded-lg border border-white/10 p-4">
                <p className="text-xs text-gray-500">Expected final state</p>
                <p className="mt-2 font-semibold text-white">{statefulResult.expectedFinalState}</p>
              </div>
            </div>

            <div className={`rounded-lg p-4 ${statefulResult.invariantPreserved ? 'bg-emerald-950/50 text-emerald-300' : statefulViolationConfirmed ? 'bg-red-950/50 text-red-300' : 'bg-amber-950/50 text-amber-300'}`}>
              <div className="flex items-center gap-2 font-medium">
                {statefulResult.invariantPreserved
                  ? <CheckCircle2 size={18} />
                  : statefulViolationConfirmed
                    ? <XCircle size={18} />
                    : <AlertTriangle size={18} />}
                {statefulResult.invariantPreserved
                  ? 'Security invariant preserved'
                  : statefulViolationConfirmed
                    ? 'Security invariant violated'
                    : 'Execution inconclusive'}
              </div>
              <p className="mt-1 text-sm opacity-80">
                {statefulResult.invariantPreserved
                  ? 'Unauthorized approval was rejected and payment state remained unchanged.'
                  : statefulViolationConfirmed
                    ? 'The unauthorized operation was accepted or the payment moved to an unexpected state.'
                    : 'The request did not establish whether authorization was bypassed. Review the response evidence and rerun the scenario.'}
              </p>
            </div>

            <div>
              <h3 className="mb-3 text-sm font-semibold text-white">Execution steps</h3>
              <div className="space-y-3">
                {statefulResult.steps.map((step, index) => (
                  <div key={step.testId} className="rounded-lg border border-white/10 p-4">
                    <div className="flex flex-wrap items-center justify-between gap-2">
                      <div>
                        <p className="text-xs text-gray-500">Step {index + 1}</p>
                        <p className="mt-1 font-medium text-white">{step.testId}</p>
                      </div>
                      <span className={`flex items-center gap-1 text-sm ${step.passed ? 'text-emerald-400' : 'text-red-400'}`}>
                        {step.passed ? <CheckCircle2 size={16} /> : <XCircle size={16} />}
                        {step.passed ? 'Passed' : 'Failed'}
                      </span>
                    </div>
                    <p className="mt-2 text-sm text-gray-400">{step.identity} → {step.endpoint}</p>
                    <div className="mt-3 flex flex-wrap gap-5 text-xs text-gray-400">
                      <span>Expected: {step.expectedStatus}</span>
                      <span>Actual: {step.actualStatus}</span>
                    </div>
                    <details className="mt-3">
                      <summary className="cursor-pointer text-xs text-violet-400">View response evidence</summary>
                      <pre className="mt-2 overflow-x-auto whitespace-pre-wrap break-all rounded-lg bg-black/40 p-3 text-xs text-gray-300">
                        {step.responseBody}

   </pre>
                    </details>
                  </div>
                ))}
              </div>
            </div>

            <div className="rounded-lg border border-white/10 p-4">
              <h3 className="text-sm font-semibold text-white">Finding persistence</h3>
              {statefulFindings.length === 0 ? (
                <p className="mt-2 text-sm text-gray-400">
                  No business-logic findings were generated for this execution.
                </p>
              ) : (
                <div className="mt-3 space-y-3">
                  {statefulFindings.map((finding) => (
                    <div key={finding.findingId} className="rounded-lg bg-red-950/40 p-3">
                      <div className="flex flex-wrap justify-between gap-2">
                        <span className="font-medium text-white">{finding.findingId}</span>
                        <span className="text-xs font-semibold text-red-400">
                          {finding.severity} · {finding.vulnerabilityType}
                        </span>
                      </div>
                      <p className="mt-2 text-sm text-gray-300">{finding.description}</p>
                      <p className="mt-2 text-xs text-gray-500">Identity: {finding.identity}</p>
                    </div>
                  ))}
                </div>
              )}
            </div>
 </div>
        )}
      </section>

      <section className="rounded-xl border border-white/10 bg-[#111116] p-6">
        <h2 className="font-semibold text-white">Recent execution history</h2>
        <p className="mt-1 text-xs text-gray-500">Latest persisted HTTP test executions (up to 200 records).</p>
        {history.length === 0 ? (
          <p className="mt-4 text-sm text-gray-500">No persisted executions yet.</p>
        ) : (
          <div className="mt-4 overflow-x-auto">
            <table className="w-full text-left text-sm">
              <thead className="text-xs text-gray-500"><tr>
                <th className="pb-3">Test</th><th className="pb-3">Identity</th>
                <th className="pb-3">Endpoint</th><th className="pb-3">HTTP</th>
                <th className="pb-3">Expected state</th><th className="pb-3">Result</th>
                <th className="pb-3">Executed</th>
              </tr></thead>
              <tbody>{history.map(item => (
                <tr key={item.id} className="border-t border-white/10">
                  <td className="py-3 text-gray-200">{item.testId}</td>
                  <td className="py-3 text-gray-400">{item.identity}</td>
                  <td className="py-3 font-mono text-xs text-gray-400">{item.endpoint}</td>
                  <td className="py-3 text-gray-400">{item.expectedStatus} / {item.actualStatus === 0 ? 'No response' : item.actualStatus}</td>
                  <td className="py-3 text-gray-400">{item.expectedState ?? '—'}</td>
                  <td className={item.passed ? 'py-3 text-emerald-400' : 'py-3 text-red-400'}>{item.passed ? 'Passed' : 'Failed'}</td>
                  <td className="py-3 text-xs text-gray-500">{new Date(item.executedAt).toLocaleString()}</td>
                </tr>
              ))}</tbody>
            </table>
          </div>
        )}
      </section>

      <section className="rounded-xl border border-white/10 bg-[#111116] p-6">
        <h2 className="font-semibold text-white">Authorization execution results</h2>
        {results.length === 0 ? (
          <p className="mt-4 text-sm text-gray-500">No authorization execution results yet.</p>
        ) : (
          <div className="mt-4 space-y-3">
            {results.map((result) => (
              <div key={result.testId} className="rounded-lg border border-white/10 p-4">
                <div className="flex items-center justify-between gap-3">
                  <span className="font-medium text-white">{result.testId}</span>
                  {result.passed ? (
                    <span className="flex items-center gap-1 text-sm text-emerald-400">
                      <CheckCircle2 size={16} /> Passed
                    </span>
                  ) : (
                    <span className="flex items-center gap-1 text-sm text-red-400">
                      <XCircle size={16} /> Failed
                    </span>
                  )}
                </div>
                <p className="mt-2 text-sm text-gray-400">{result.identity} → {result.endpoint}</p>
                <div className="mt-3 flex gap-6 text-xs text-gray-400">
                  <span>Expected: {result.expectedStatus}</span>
                  <span>Actual: {result.actualStatus === 0 ? 'No HTTP response' : result.actualStatus}</span>
                </div>
                <details className="mt-3">
  <summary className="cursor-pointer text-xs text-violet-400">View response evidence</summary>
                  <pre className="mt-2 overflow-x-auto whitespace-pre-wrap break-all rounded-lg bg-black/40 p-3 text-xs text-gray-300">
                    {result.responseBody}
                  </pre>
                </details>
              </div>
            ))}
          </div>
        )}
      </section>
    </div>
  )
}

export default TestRunsPage