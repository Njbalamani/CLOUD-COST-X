import { useEffect, useRef, useState } from 'react'
import client from '../api/client'
import Icon from './Icon'

type SavedView = {
  id: string
  name: string
  resourceType: string
  filters: string
  shared: boolean
  isDefault: boolean
  owned: boolean
}

export default function SavedViews({
  resourceType,
  filters,
  onApply
}: {
  resourceType: string
  filters: Record<string, string>
  onApply: (filters: Record<string, string>) => void
}) {
  const [views, setViews] = useState<SavedView[]>([])
  const [selected, setSelected] = useState('')
  const [error, setError] = useState('')
  const [showSave, setShowSave] = useState(false)
  const [saveName, setSaveName] = useState('')
  const [shared, setShared] = useState(false)
  const [confirmDelete, setConfirmDelete] = useState(false)
  const appliedDefault = useRef('')

  const load = () => {
    client
      .get('/v1/saved-views', { params: { resourceType } })
      .then((res) => {
        const loaded = res.data as SavedView[]
        setViews(loaded)
        const preferred = loaded.find((view) => view.isDefault)
        if (!preferred) return
        setSelected(preferred.id)
        if (appliedDefault.current === resourceType) return
        appliedDefault.current = resourceType
        try {
          onApply(JSON.parse(preferred.filters))
        } catch {
          setError('Saved view contains invalid filters')
        }
      })
      .catch((e: any) => setError(e.response?.data?.message || 'Failed to load saved views'))
  }

  useEffect(() => {
    load()
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [resourceType])

  useEffect(() => setConfirmDelete(false), [selected])

  const apply = () => {
    const view = views.find((item) => item.id === selected)
    if (!view) return
    try {
      onApply(JSON.parse(view.filters))
      setError('')
    } catch {
      setError('Saved view contains invalid filters')
    }
  }

  const save = async () => {
    if (!saveName.trim()) {
      setError('Give your view a name')
      return
    }
    try {
      await client.post('/v1/saved-views', {
        name: saveName.trim(),
        resourceType,
        filters: JSON.stringify(filters),
        shared
      })
      setSaveName('')
      setShared(false)
      setShowSave(false)
      setError('')
      load()
    } catch (e: any) {
      setError(e.response?.data?.message || 'Failed to save view')
    }
  }

  const selectedView = views.find((view) => view.id === selected)

  const setDefault = async () => {
    if (!selected) return
    try {
      await client.post(`/v1/saved-views/${selected}/default`)
      load()
    } catch (e: any) {
      setError(e.response?.data?.message || 'Failed to set default view')
    }
  }

  const remove = async () => {
    if (!selected) return
    if (!confirmDelete) {
      setConfirmDelete(true)
      return
    }
    try {
      await client.delete(`/v1/saved-views/${selected}`)
      setSelected('')
      load()
    } catch (e: any) {
      setError(e.response?.data?.message || 'Failed to delete view')
    }
  }

  return (
    <div className="saved-views">
      <div className="row saved-view-bar">
        <label className="saved-view-select">
          Saved view
          <select value={selected} onChange={(e) => setSelected(e.target.value)}>
            <option value="">Select a view</option>
            {views.map((view) => (
              <option key={view.id} value={view.id}>
                {view.name}
                {view.shared ? ' (shared)' : ''}
                {view.isDefault ? ' [default]' : ''}
              </option>
            ))}
          </select>
        </label>
        <button type="button" className="btn secondary" onClick={apply} disabled={!selected}>
          <Icon name="bookmark" size={15} />
          Apply
        </button>
        {selectedView?.owned && !selectedView.isDefault && (
          <button type="button" className="btn secondary" onClick={setDefault}>
            Set default
          </button>
        )}
        {selectedView?.owned && (
          <button type="button" className="btn secondary" onClick={remove}>
            {confirmDelete ? 'Confirm delete' : 'Delete'}
          </button>
        )}
        <button type="button" className="btn secondary" onClick={() => setShowSave((open) => !open)}>
          <Icon name={showSave ? 'close' : 'spark'} size={15} />
          {showSave ? 'Close' : 'Save current'}
        </button>
        {error && <span className="muted">{error}</span>}
      </div>
      {showSave && (
        <div className="row inline-panel">
          <label>
            View name
            <input
              value={saveName}
              onChange={(e) => setSaveName(e.target.value)}
              placeholder="e.g. Production AWS spend"
              autoFocus
            />
          </label>
          <label className="checkbox-row">
            <input type="checkbox" checked={shared} onChange={(e) => setShared(e.target.checked)} />
            Share with organization
          </label>
          <button type="button" className="btn" onClick={save}>
            Save view
          </button>
        </div>
      )}
      {confirmDelete && selectedView && (
        <div className="row inline-panel danger-panel">
          <Icon name="alert" size={16} />
          <span>Delete “{selectedView.name}”?</span>
          <button type="button" className="btn" onClick={remove}>
            Delete
          </button>
          <button type="button" className="btn secondary" onClick={() => setConfirmDelete(false)}>
            Cancel
          </button>
        </div>
      )}
    </div>
  )
}
