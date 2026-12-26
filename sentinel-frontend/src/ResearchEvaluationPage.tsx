import { useState } from 'react'
import api from './api/client'

interface ResearchMetrics {
  truePositives: number
  falsePositives: number
  trueNegatives: number
  falseNegatives: number
  precision: number
  recall: number
  f1Score: number
  accuracy: number
  falsePositiveRate: number
}

const initialGroundTruth = '[true, false, true, false]'
const initialPredictions = '[true, true, true, false]'

export default function ResearchEvaluationPage() {
  const [groundTruth, setGroundTruth] = useState(initialGroundTruth)
  const [predictions, setPredictions] = useState(initialPredictions)
  const [metrics, setMetrics] = useState<ResearchMetrics | null>(null)
  const [error, setError] = useState('')
  const [loading, setLoading] = useState(false)
  const [strategyPredictions, setStrategyPredictions] = useState('{\n  "RULE_BASED": [true, true, true, false],\n  "GRAPH_GUIDED": [true, false, true, false]\n}')
  const [strategyResults, setStrategyResults] = useState<Record<string, ResearchMetrics> | null>(null)

  async function evaluate() {
    setError('')
    setMetrics(null)
    let actual: unknown
    let predicted: unknown
    try {
      actual = JSON.parse(groundTruth)
      predicted = JSON.parse(predictions)
    } catch {
      setError('Enter valid JSON arrays containing only true and false values.')
      return
    }
    if (!Array.isArray(actual) || !Array.isArray(predicted)
      || actual.length === 0 || predicted.length !== actual.length
      || actual.some(v => typeof v !== 'boolean')
      || predicted.some(v => typeof v !== 'boolean')) {
      setError('Both inputs must be non-empty arrays containing only true and false.')
      return
    }
    setLoading(true)
    try {
      const response = await api.post<ResearchMetrics>('/research/metrics', {
        groundTruth: actual,
        predictions: predicted,
      })
      setMetrics(response.data)
    } catch (requestError) {
      setError(requestError instanceof Error ? requestError.message : 'Evaluation request failed.')
    } finally {
      setLoading(false)
    }
  }

  async function compareStrategies() {
    setError('')
    setStrategyResults(null)
    let actual: unknown
    let strategies: unknown
    try {
      actual = JSON.parse(groundTruth)
      strategies = JSON.parse(strategyPredictions)
    } catch {
      setError('Enter valid JSON for ground truth and strategy predictions.')
      return
    }
    if (!Array.isArray(actual) || actual.length === 0
      || actual.some(value => typeof value !== 'boolean')
      || typeof strategies !== 'object' || strategies === null
      || Array.isArray(strategies) || Object.keys(strategies).length === 0
      || Object.values(strategies).some(value => !Array.isArray(value)
        || value.length !== actual.length || value.length === 0
        || value.some(label => typeof label !== 'boolean'))) {
      setError('Ground truth and each strategy must be non-empty boolean arrays.')
      return
    }
    setLoading(true)
    try {
      const response = await api.post<Record<string, ResearchMetrics>>('/research/metrics/compare', {
        groundTruth: actual,
        predictionsByStrategy: strategies,
      })
      setStrategyResults(response.data)
    } catch (requestError) {
      setError(requestError instanceof Error ? requestError.message : 'Strategy comparison failed.')
    } finally {
      setLoading(false)
    }
  }

  const values = metrics ? [
    ['Precision', metrics.precision],
    ['Recall', metrics.recall],
    ['F1 score', metrics.f1Score],
    ['Accuracy', metrics.accuracy],
    ['False positive rate', metrics.falsePositiveRate],
  ] as const : []

  return (
    <section className="space-y-6">
      <div>
        <h3 className="text-2xl font-semibold text-white">Research evaluation</h3>
        <p className="mt-2 max-w-3xl text-sm text-gray-500">
          Compare detector predictions against a manually established benchmark ground truth.
          Each array position must refer to the same scenario. This page calculates metrics;
          it does not create or verify ground-truth labels.
        </p>
      </div>

      <div className="grid gap-5 lg:grid-cols-2">
        <label className="block rounded-xl border border-white/10 bg-[#111116] p-5">
          <span className="text-sm font-medium text-white">Ground-truth labels</span>
          <span className="mt-1 block text-xs text-gray-500">true = vulnerability present; false = absent</span>
          <textarea value={groundTruth} onChange={event => setGroundTruth(event.target.value)}
            rows={7} spellCheck={false}
            className="mt-4 w-full rounded-lg border border-white/10 bg-black/30 p-3 font-mono text-sm text-gray-200 outline-none focus:border-violet-500" />
        </label>
        <label className="block rounded-xl border border-white/10 bg-[#111116] p-5">
          <span className="text-sm font-medium text-white">Detector predictions</span>
          <span className="mt-1 block text-xs text-gray-500">Boolean output for the same scenarios, in the same order</span>
          <textarea value={predictions} onChange={event => setPredictions(event.target.value)}
            rows={7} spellCheck={false}
            className="mt-4 w-full rounded-lg border border-white/10 bg-black/30 p-3 font-mono text-sm text-gray-200 outline-none focus:border-violet-500" />
        </label>
      </div>

      <button onClick={evaluate} disabled={loading}
        className="rounded-lg bg-violet-600 px-5 py-2.5 text-sm font-medium text-white hover:bg-violet-500 disabled:opacity-50">
        {loading ? 'Calculating…' : 'Calculate metrics'}
      </button>

      {error && <p role="alert" className="rounded-lg border border-red-500/30 bg-red-500/10 p-3 text-sm text-red-300">{error}</p>}

      <div className="rounded-xl border border-white/10 bg-[#111116] p-6">
        <h4 className="font-semibold text-white">Compare completed strategies</h4>
        <p className="mt-1 text-xs text-gray-500">
          Provide predictions from completed runs, aligned to the same reviewed ground-truth scenarios. These sample values are placeholders, not experimental results.
        </p>
        <textarea value={strategyPredictions} onChange={event => setStrategyPredictions(event.target.value)}
          rows={6} spellCheck={false} aria-label="Strategy predictions JSON"
          className="mt-4 w-full rounded-lg border border-white/10 bg-black/30 p-3 font-mono text-sm text-gray-200 outline-none focus:border-violet-500" />
        <button onClick={compareStrategies} disabled={loading}
          className="mt-3 rounded-lg bg-violet-600 px-5 py-2.5 text-sm font-medium text-white hover:bg-violet-500 disabled:opacity-50">
          Compare strategies
        </button>
        {strategyResults && (
          <div className="mt-5 overflow-x-auto">
            <table className="w-full text-left text-sm">
              <thead className="text-xs text-gray-500"><tr>
                <th className="pb-3">Strategy</th><th className="pb-3">Precision</th>
                <th className="pb-3">Recall</th><th className="pb-3">F1</th><th className="pb-3">Accuracy</th><th className="pb-3">FPR</th>
              </tr></thead>
              <tbody>{Object.entries(strategyResults).map(([name, result]) => (
                <tr key={name} className="border-t border-white/10">
                  <td className="py-3 font-medium text-white">{name}</td>
                  <td className="py-3 text-gray-300">{(result.precision * 100).toFixed(2)}%</td>
                  <td className="py-3 text-gray-300">{(result.recall * 100).toFixed(2)}%</td>
                  <td className="py-3 text-gray-300">{(result.f1Score * 100).toFixed(2)}%</td>
                  <td className="py-3 text-gray-300">{(result.accuracy * 100).toFixed(2)}%</td>
                  <td className="py-3 text-gray-300">{(result.falsePositiveRate * 100).toFixed(2)}%</td>
                </tr>
              ))}</tbody>
            </table>
          </div>
        )}
      </div>

      {metrics && (
        <div className="space-y-5 rounded-xl border border-white/10 bg-[#111116] p-6">
          <div>
            <h4 className="font-semibold text-white">Evaluation results</h4>
            <p className="mt-1 text-xs text-gray-500">Metrics returned by the API Sentinel backend</p>
          </div>
          <div className="grid gap-3 sm:grid-cols-2 xl:grid-cols-4">
            {values.map(([label, value]) => (
              <div key={label} className="rounded-lg border border-white/10 bg-black/20 p-4">
                <p className="text-xs text-gray-500">{label}</p>
                <p className="mt-2 text-2xl font-semibold text-white">{(value * 100).toFixed(2)}%</p>
              </div>
            ))}
          </div>
          <div className="grid gap-3 sm:grid-cols-4">
            {[
              ['True positives', metrics.truePositives],
              ['False positives', metrics.falsePositives],
              ['True negatives', metrics.trueNegatives],
              ['False negatives', metrics.falseNegatives],
            ].map(([label, value]) => (
              <div key={label} className="rounded-lg border border-white/10 p-3">
                <p className="text-xs text-gray-500">{label}</p>
                <p className="mt-1 text-xl font-semibold text-white">{value}</p>
              </div>
            ))}
          </div>
        </div>
      )}
    </section>
  )
}
