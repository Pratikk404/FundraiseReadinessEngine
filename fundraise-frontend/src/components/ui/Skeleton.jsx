export function SkeletonLine({ className = '' }) {
  return <div className={`c-skel ${className}`} />
}

export function SkeletonCard({ className = '' }) {
  return (
    <div className={`stock c-panel ${className}`}>
      <SkeletonLine className="w-1/3" style={{ height: '1.25rem' }} />
      <SkeletonLine className="w-full" style={{ marginTop: 'var(--space-md)' }} />
      <SkeletonLine className="w-2/3" style={{ marginTop: 'var(--space-xs)' }} />
      <div className="flex gap-2" style={{ marginTop: 'var(--space-md)' }}>
        <SkeletonLine className="w-20" />
        <SkeletonLine className="w-16" />
      </div>
    </div>
  )
}

export function SkeletonDashboard() {
  return (
    <div>
      <div className="c-head">
        <div>
          <SkeletonLine style={{ width: '12rem', height: '1.75rem' }} />
          <SkeletonLine style={{ width: '16rem', marginTop: 'var(--space-xs)' }} />
        </div>
        <SkeletonLine style={{ width: '8rem', height: '2.75rem' }} />
      </div>

      <div className="c-table">
        {[1, 2, 3].map((row) => (
          <div
            key={row}
            className="c-row"
            style={{ cursor: 'default', pointerEvents: 'none' }}
          >
            <SkeletonLine style={{ width: '60%', height: '1.1rem' }} />
            <SkeletonLine style={{ width: '5rem' }} />
            <SkeletonLine style={{ width: '5.5rem' }} />
            <SkeletonLine style={{ width: '6rem' }} />
            <div className="c-actions">
              <SkeletonLine style={{ width: '9rem', height: '1.9rem' }} />
            </div>
          </div>
        ))}
      </div>
    </div>
  )
}
