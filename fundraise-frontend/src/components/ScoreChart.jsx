import { useQuery } from '@tanstack/react-query'
import { complianceAPI } from '../lib/api'

const CATEGORY_LABELS = {
  CAP_TABLE: 'Cap table',
  DPIIT: 'DPIIT',
  FEMA: 'FEMA',
  ESOP: 'ESOP',
  SHARE_STRUCTURE: 'Share structure',
  VALUATION: 'Valuation',
}

const CATEGORY_ORDER = ['CAP_TABLE', 'DPIIT', 'ESOP', 'SHARE_STRUCTURE', 'VALUATION', 'FEMA']

const sortByCategory = (entries) =>
  [...entries].sort((a, b) => {
    const ai = CATEGORY_ORDER.indexOf(a[0])
    const bi = CATEGORY_ORDER.indexOf(b[0])
    return (ai === -1 ? 99 : ai) - (bi === -1 ? 99 : bi)
  })

export default function ScoreChart({ companyId }) {
  const { data: history, isLoading } = useQuery({
    queryKey: ['scoreHistory', companyId],
    queryFn: () => complianceAPI.getScoreHistory(companyId).then(r => r.data),
    enabled: !!companyId,
  })

  if (isLoading) {
    return (
      <div className="stock c-panel" role="status" aria-label="Loading scores">
        <div className="c-skel" style={{ width: '40%' }} />
        <div className="c-skel" style={{ marginTop: 'var(--space-md)' }} />
        <div className="c-skel" style={{ marginTop: 'var(--space-sm)' }} />
      </div>
    )
  }

  if (!history || history.length === 0) {
    return (
      <div className="stock c-panel">
        <div className="c-panel-head">
          <h2>Readiness scores</h2>
        </div>
        <p className="c-note" style={{ marginTop: 'var(--space-md)' }}>
          No scores yet. Run a compliance check first.
        </p>
      </div>
    )
  }

  const latest = history[0]
  const previous = history.length > 1 ? history[1] : null

  return (
    <div className="stock c-panel">
      <div className="c-panel-head">
        <h2>Readiness scores</h2>
        {previous && (
          <span className="c-note">{getOverallTrend(latest.overallScore, previous.overallScore)}</span>
        )}
      </div>

      <p style={{ marginTop: 'var(--space-md)' }}>
        <span className="c-score c-score--sm fig">{latest.overallScore}%</span>
        <span className="c-note" style={{ marginLeft: 'var(--space-xs)' }}>overall readiness</span>
      </p>

      <div style={{ marginTop: 'var(--space-md)' }}>
        {sortByCategory(Object.entries(latest.categoryScores || {})).map(([category, score]) => {
          const prevScore = previous?.categoryScores?.[category]
          return (
            <div key={category}>
              <div className="c-metric">
                <span>{CATEGORY_LABELS[category] || category}</span>
                <span className="fig" style={{ color: 'var(--color-ink)' }}>{score}%</span>
              </div>
              <div className="c-track">
                <div className="c-track-fill" style={{ '--value': Number(score) / 100 }} />
              </div>
              {prevScore !== undefined && prevScore !== null && Number(score) !== Number(prevScore) && (
                <p className="c-note" style={{ marginTop: '2px' }}>
                  {getTrendIcon(Number(score), Number(prevScore))} from {prevScore}%
                </p>
              )}
            </div>
          )
        })}
      </div>

      {history.length > 1 && (
        <p className="c-note" style={{ marginTop: 'var(--space-md)' }}>
          {history.length} checks recorded
        </p>
      )}
    </div>
  )
}

function getOverallTrend(current, previous) {
  const diff = Number(current) - Number(previous)
  if (diff > 0) return `↑ +${diff.toFixed(0)}% since the last check`
  if (diff < 0) return `↓ ${diff.toFixed(0)}% since the last check`
  return '→ same as the last check'
}

function getTrendIcon(current, previous) {
  const diff = current - previous
  if (diff > 0) return '↑'
  if (diff < 0) return '↓'
  return '→'
}
