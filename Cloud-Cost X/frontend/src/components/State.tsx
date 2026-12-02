import Icon from './Icon'

export function Loading({ label = 'Loading workspace data...' }: { label?: string }) {
  return (
    <div className="state state-loading" aria-busy="true" aria-label={label}>
      <div className="skeleton-row">
        <span className="skeleton skeleton-dot" />
        <span className="skeleton skeleton-line" />
      </div>
      <div className="skeleton-grid">
        <span className="skeleton skeleton-card" />
        <span className="skeleton skeleton-card" />
        <span className="skeleton skeleton-card" />
      </div>
      <div className="skeleton skeleton-table" />
      <span className="sr-only">{label}</span>
    </div>
  )
}

export function ErrorState({ message }: { message: string }) {
  return (
    <div className="state error">
      <span className="state-icon">
        <Icon name="alert" size={19} />
      </span>
      <span>{message}</span>
    </div>
  )
}

export function Empty({ label = 'No data available.' }: { label?: string }) {
  return (
    <div className="state empty">
      <span className="state-icon">
        <Icon name="spark" size={19} />
      </span>
      <span>{label}</span>
    </div>
  )
}
