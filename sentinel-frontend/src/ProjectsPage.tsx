import { useEffect, useState } from 'react'
import { Database, Plus, RefreshCw, Save, Trash2 } from 'lucide-react'
import api from './api/client'

interface SecurityGraphDefinition {
  identities: unknown[]
  roles: unknown[]
  resources: unknown[]
  identityRoles: unknown[]
  ownerships: unknown[]
  endpointAccesses: unknown[]
  endpointRoleRequirements: unknown[]
  endpoints: unknown[]
  workflowStates: unknown[]
  workflowTransitions: unknown[]
  endpointWorkflowPolicies: unknown[]
}

interface SecurityProject {
  id: string
  name: string
  description?: string | null
  targetBaseUrl?: string | null
  graphDefinition: SecurityGraphDefinition
  createdAt: string
  updatedAt: string
}

const emptyGraph: SecurityGraphDefinition = {
  identities: [], roles: [], resources: [], identityRoles: [], ownerships: [],
  endpointAccesses: [], endpointRoleRequirements: [], endpoints: [],
  workflowStates: [], workflowTransitions: [], endpointWorkflowPolicies: [],
}

export default function ProjectsPage() {
  const [projects, setProjects] = useState<SecurityProject[]>([])
  const [selectedId, setSelectedId] = useState<string | null>(null)
  const [name, setName] = useState('')
  const [description, setDescription] = useState('')
  const [targetBaseUrl, setTargetBaseUrl] = useState('http://127.0.0.1:8081')
  const [graphJson, setGraphJson] = useState(JSON.stringify(emptyGraph, null, 2))
  const [busy, setBusy] = useState(false)
  const [message, setMessage] = useState('')

  async function loadProjects() {
    setBusy(true)
    try {
      const response = await api.get<SecurityProject[]>('/projects')
      setProjects(response.data)
    } catch {
      setMessage('Could not load saved projects. Check that the backend and database are running.')
    } finally {
      setBusy(false)
    }
  }

  useEffect(() => { void loadProjects() }, [])

  function resetForm() {
    setSelectedId(null); setName(''); setDescription('')
    setTargetBaseUrl('http://127.0.0.1:8081')
    setGraphJson(JSON.stringify(emptyGraph, null, 2))
    setMessage('')
  }

  function selectProject(project: SecurityProject) {
    setSelectedId(project.id); setName(project.name)
    setDescription(project.description ?? '')
    setTargetBaseUrl(project.targetBaseUrl ?? '')
    setGraphJson(JSON.stringify(project.graphDefinition, null, 2))
    setMessage('')
  }

  async function saveProject() {
    setMessage('')
    let graphDefinition: SecurityGraphDefinition
    try {
      graphDefinition = JSON.parse(graphJson) as SecurityGraphDefinition
    } catch {
      setMessage('Graph definition must be valid JSON.')
      return
    }
    setBusy(true)
    try {
      const body = { name, description, targetBaseUrl, graphDefinition }
      const response = selectedId
        ? await api.put<SecurityProject>(`/projects/${selectedId}`, body)
        : await api.post<SecurityProject>('/projects', body)
      setSelectedId(response.data.id)
      setMessage('Project saved.')
      await loadProjects()
    } catch (error: unknown) {
      const detail = typeof error === 'object' && error !== null && 'response' in error
        ? String((error as { response?: { data?: { detail?: string; message?: string } } }).response?.data?.detail
          ?? (error as { response?: { data?: { message?: string } } }).response?.data?.message
          ?? 'Save failed. Check the graph model and target URL.')
        : 'Save failed. Check the graph model and target URL.'
      setMessage(detail)
    } finally {
      setBusy(false)
    }
  }

  async function deleteProject(project: SecurityProject) {
    if (!window.confirm(`Delete project "${project.name}"?`)) return
    setBusy(true)
    try {
      await api.delete(`/projects/${project.id}`)
      if (selectedId === project.id) resetForm()
      await loadProjects()
      setMessage('Project deleted.')
    } catch {
      setMessage('Could not delete project.')
    } finally {
      setBusy(false)
    }
  }

  return (
    <div className="grid gap-6 xl:grid-cols-[minmax(260px,0.8fr)_minmax(0,1.6fr)]">
      <section className="rounded-xl border border-white/10 bg-[#111116] p-5">
        <div className="flex items-center justify-between">
          <div>
            <h3 className="font-semibold text-white">Saved projects</h3>
            <p className="mt-1 text-xs text-gray-500">Reusable targets and security graph snapshots</p>
          </div>
          <button onClick={() => void loadProjects()} disabled={busy} className="rounded-lg p-2 text-gray-400 hover:bg-white/5 hover:text-white" aria-label="Refresh projects">
            <RefreshCw size={16} />
          </button>
        </div>
        <div className="mt-5 space-y-2">
          {projects.length === 0 && <p className="rounded-lg border border-dashed border-white/10 p-4 text-sm text-gray-500">No saved projects yet.</p>}
          {projects.map(project => (
            <div key={project.id} className={`rounded-lg border p-3 ${selectedId === project.id ? 'border-violet-500/50 bg-violet-500/10' : 'border-white/10 bg-white/[0.02]'}`}>
              <button onClick={() => selectProject(project)} className="w-full text-left">
                <p className="text-sm font-medium text-white">{project.name}</p>
                <p className="mt-1 truncate text-xs text-gray-500">{project.targetBaseUrl || 'No target URL saved'}</p>
                <p className="mt-2 text-[11px] text-gray-600">Updated {new Date(project.updatedAt).toLocaleString()}</p>
              </button>
              <button onClick={() => void deleteProject(project)} disabled={busy} className="mt-2 flex items-center gap-1 text-xs text-red-400 hover:text-red-300">
                <Trash2 size={12} /> Delete
              </button>
            </div>
          ))}
        </div>
      </section>

      <section className="rounded-xl border border-white/10 bg-[#111116] p-5">
        <div className="flex flex-wrap items-center justify-between gap-3">
          <div>
            <h3 className="font-semibold text-white">{selectedId ? 'Edit security project' : 'Create security project'}</h3>
            <p className="mt-1 text-xs text-gray-500">Credentials are never stored in project snapshots.</p>
          </div>
          <button onClick={resetForm} className="flex items-center gap-2 rounded-lg border border-white/10 px-3 py-2 text-xs text-gray-300 hover:bg-white/5">
            <Plus size={14} /> New project
          </button>
        </div>
        <div className="mt-5 grid gap-4 sm:grid-cols-2">
          <label className="text-xs text-gray-400">Project name
            <input value={name} onChange={event => setName(event.target.value)} maxLength={120} className="mt-2 w-full rounded-lg border border-white/10 bg-[#09090b] px-3 py-2.5 text-sm text-white outline-none focus:border-violet-500" placeholder="Sentinel Bank model" />
          </label>
          <label className="text-xs text-gray-400">Target base URL
            <input value={targetBaseUrl} onChange={event => setTargetBaseUrl(event.target.value)} className="mt-2 w-full rounded-lg border border-white/10 bg-[#09090b] px-3 py-2.5 text-sm text-white outline-none focus:border-violet-500" placeholder="http://127.0.0.1:8081" />
          </label>
        </div>
        <label className="mt-4 block text-xs text-gray-400">Description
          <input value={description} onChange={event => setDescription(event.target.value)} maxLength={1000} className="mt-2 w-full rounded-lg border border-white/10 bg-[#09090b] px-3 py-2.5 text-sm text-white outline-none focus:border-violet-500" placeholder="What this model represents" />
        </label>
        <label className="mt-4 block text-xs text-gray-400">Security graph definition (JSON)
          <textarea value={graphJson} onChange={event => setGraphJson(event.target.value)} spellCheck={false} rows={20} className="mt-2 w-full rounded-lg border border-white/10 bg-[#09090b] p-3 font-mono text-xs leading-5 text-gray-300 outline-none focus:border-violet-500" />
        </label>
        <div className="mt-4 flex flex-wrap items-center gap-3">
          <button onClick={() => void saveProject()} disabled={busy || !name.trim()} className="flex items-center gap-2 rounded-lg bg-violet-600 px-4 py-2.5 text-sm font-medium text-white hover:bg-violet-500 disabled:opacity-50">
            <Save size={15} /> {selectedId ? 'Update project' : 'Save project'}
          </button>
          <span className="text-xs text-gray-500">{busy ? 'Working…' : message}</span>
        </div>
        <div className="mt-4 flex items-start gap-2 rounded-lg border border-white/10 bg-white/[0.02] p-3 text-xs text-gray-500">
          <Database size={15} className="mt-0.5 shrink-0" />
          Saved graph definitions are validated by the backend. Target URL metadata does not bypass the scanner's separate host allowlist.
        </div>
      </section>
    </div>
  )
}
