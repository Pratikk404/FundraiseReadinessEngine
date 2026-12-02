import { useState } from 'react'
import { useParams, Link } from 'react-router-dom'
import { useQuery } from '@tanstack/react-query'
import { complianceAPI } from '../lib/api'

const CATEGORY_TITLE = {
  CAP_TABLE: 'Cap table',
  DPIIT: 'DPIIT and startup status',
  ESOP: 'ESOP',
  SHARE_STRUCTURE: 'Share structure',
  VALUATION: 'Valuation',
  FEMA: 'FEMA reporting',
}

const READINESS = {
  READY: { label: 'Ready for fundraise', ready: 'true' },
  NEAR_READY: { label: 'Near ready', ready: 'false' },
  READY_WITH_GAPS: { label: 'Ready as far as checked', ready: 'false' },
  NOT_READY: { label: 'Not ready', ready: 'false' },
  NOT_CHECKED: { label: 'Not checked yet', ready: 'unknown' },
}

const SEVERITY_TONE = { CRITICAL: 'critical', WARNING: 'warning', INFO: 'info' }

const EFFORT_LABEL = {
  QUICK_FIX: 'quick fix',
  MODERATE: 'moderate',
  NEEDS_ADVISOR: 'needs an advisor',
}

export default function GapReport() {
  const { companyId } = useParams()
  const [expandedFinding, setExpandedFinding] = useState(null)

  const { data: report, isLoading, error } = useQuery({
    queryKey: ['gapReport', companyId],
    queryFn: () => complianceAPI.getGapReport(companyId).then(r => r.data),
  })

  const { data: guides } = useQuery({
    queryKey: ['guides'],
    queryFn: () => complianceAPI.getAllGuides().then(r => r.data),
  })

  const handlePrint = async () => {
    try {
      const { data: html } = await complianceAPI.getPdfReport(companyId)
      const printWindow = window.open('', '_blank')
      printWindow.document.write(html)
      printWindow.document.close()
      printWindow.print()
    } catch (err) {
      console.error('Failed to load report:', err)
    }
  }

  const toggleFinding = (findingId) => {
    setExpandedFinding(expandedFinding === findingId ? null : findingId)
  }

  if (isLoading) {
    return <div className="c-spinner" role="status" aria-label="Loading report" />
  }

  if (error) {
    return (
      <div className="c-empty">
        <h2>Failed to load report</h2>
        <p>Run a compliance check first, then open the report again.</p>
        <div className="c-empty-action">
          <Link to="/app" className="btn btn--card">Back to companies</Link>
        </div>
      </div>
    )
  }

  const readiness = READINESS[report?.readiness] || READINESS.NOT_READY
  const summary = report?.severitySummary || {}
  const score = report?.overallScore

  return (
    <div className="c-report stock">
      <div className="c-head">
        <div>
          <Link to="/app" className="c-back">Back to companies</Link>
          <h1 style={{ marginTop: 'var(--space-xs)' }}>{report?.companyName}</h1>
          <p className="c-sub">Gap report, generated from the last compliance check.</p>
        </div>
        <button type="button" onClick={handlePrint} className="btn btn--ink">
          Export PDF
        </button>
      </div>

      <div className="c-score-band">
        <div>
          <span className="c-stamp" data-ready={readiness.ready}>{readiness.label}</span>
          {report?.coverage && (
            <p className="c-note" style={{ marginTop: 'var(--space-md)' }}>
              Checked {report.coverage.checkedCount} of {report.coverage.rulesRun} rules.
            </p>
          )}
        </div>

        <div className="c-stats" style={{ marginTop: 0 }}>
          <div className="c-stat">
            <div className="c-stat-figure">{summary.CRITICAL || 0}</div>
            <div className="c-stat-label">critical</div>
          </div>
          <div className="c-stat">
            <div className="c-stat-figure">{summary.WARNING || 0}</div>
            <div className="c-stat-label">warnings</div>
          </div>
          <div className="c-stat">
            <div className="c-stat-figure">{summary.INFO || 0}</div>
            <div className="c-stat-label">info</div>
          </div>
        </div>
      </div>

      {report?.coverage?.notChecked?.length > 0 && (
        <section className="stock c-coverage">
          <h2>What this report did not check</h2>
          <p className="c-action-text" style={{ marginTop: 'var(--space-xs)' }}>
            Checked {report.coverage.checkedCount} of {report.coverage.rulesRun} checks. The rest could not
            run because the data below is missing, and no finding there is not a pass.
          </p>
          <ul className="c-coverage-list">
            {report.coverage.notChecked.map((gap) => (
              <li key={gap.ruleId}>
                <span className="fig">{gap.ruleId}</span>
                {gap.reason}
              </li>
            ))}
          </ul>
        </section>
      )}

      {report?.priorityActions?.length > 0 && (
        <section className="c-section">
          <div className="c-section-head">
            <h2>Priority actions</h2>
            <span className="c-note">in the order to do them</span>
          </div>
          <ol className="c-actions-list">
            {report.priorityActions.map((action, index) => (
              <li key={index}>
                <span className="c-action-num fig">{index + 1}</span>
                <div>
                  <p className="c-action-cat">{action.category}</p>
                  <p className="c-action-text">{action.action}</p>
                </div>
              </li>
            ))}
          </ol>
        </section>
      )}

      {report?.categoryBreakdown && Object.entries(report.categoryBreakdown).map(([category, findings]) => (
        <section className="c-section" key={category}>
          <div className="c-section-head">
            <h2>{CATEGORY_TITLE[category] || category.replace(/_/g, ' ').toLowerCase()}</h2>
            <span className="c-note">
              {findings.length} {findings.length === 1 ? 'finding' : 'findings'}
            </span>
          </div>

          {findings.map((finding) => {
            const guide = guides?.[finding.ruleId]
            const isExpanded = expandedFinding === finding.id

            return (
              <article className="c-find" key={finding.id}>
                <button
                  type="button"
                  className="c-find-btn"
                  onClick={() => toggleFinding(finding.id)}
                  aria-expanded={isExpanded}
                >
                  <span>
                    <span className="c-find-desc">{finding.description}</span>
                    <span className="c-find-meta">
                      <span className="c-tag" data-tone={SEVERITY_TONE[finding.severity]}>
                        {finding.severity.toLowerCase()}
                      </span>
                      <span className="c-find-rule">{finding.ruleId}</span>
                      {guide && <span className="c-tag">{EFFORT_LABEL[guide.effortLevel] || guide.effortLevel}</span>}
                      {guide?.estimatedTime && <span className="c-note">{guide.estimatedTime}</span>}
                    </span>
                  </span>
                  <span className="c-find-toggle" aria-hidden="true">{isExpanded ? '−' : '+'}</span>
                </button>

                {isExpanded && guide && (
                  <div className="c-guide">
                    <div className="c-guide-block">
                      <h4>Why this matters</h4>
                      <p>{guide.whyItMatters}</p>
                    </div>

                    <div className="c-guide-block">
                      <h4>How to fix it</h4>
                      <ol className="c-guide-steps">
                        {guide.howToFix.map((step, index) => (
                          <li key={index}><span>{step}</span></li>
                        ))}
                      </ol>
                    </div>

                    <div className="c-guide-block">
                      <h4>What good looks like</h4>
                      <p>{guide.whatGoodLooksLike}</p>
                    </div>

                    {guide.relatedCases?.length > 0 && (
                      <div className="c-guide-block">
                        <h4>Related cases</h4>
                        <ul className="c-coverage-list">
                          {guide.relatedCases.map((relatedCase, index) => (
                            <li key={index}>{relatedCase}</li>
                          ))}
                        </ul>
                      </div>
                    )}

                    <div className="c-guide-meta">
                      {guide.estimatedTime && <span>{guide.estimatedTime}</span>}
                      {guide.needsAdvisor && <span>Professional help recommended</span>}
                    </div>
                  </div>
                )}

                {isExpanded && !guide && (
                  <div className="c-guide">
                    <p className="c-note">No fix guide is stored for this rule yet.</p>
                  </div>
                )}
              </article>
            )
          })}
        </section>
      ))}

      {report?.narrative && (
        <details className="c-narrative">
          <summary>Detailed analysis</summary>
          <Narrative text={report.narrative} />
        </details>
      )}
    </div>
  )
}

// The narrative carries emoji from the server; the report sets its headings in type.
function stripLeadingMarks(text) {
  return text.replace(/^[\p{Extended_Pictographic}\uFE0F\u200D\s]+/u, '')
}

function renderInline(text) {
  return text.split(/(\*\*[^*]+\*\*)/g).map((part, i) =>
    part.startsWith('**') && part.endsWith('**')
      ? <strong key={i}>{part.slice(2, -2)}</strong>
      : <span key={i}>{part}</span>
  )
}

function Narrative({ text }) {
  if (!text) return null

  return (
    <div>
      {text.split('\n').map((line, i) => {
        const trimmed = line.trim()
        if (!trimmed) return null
        if (trimmed.startsWith('### ')) {
          return <h4 key={i}>{renderInline(stripLeadingMarks(trimmed.slice(4)))}</h4>
        }
        if (trimmed.startsWith('## ') || trimmed.startsWith('# ')) {
          const heading = trimmed.startsWith('## ') ? trimmed.slice(3) : trimmed.slice(2)
          return <h3 key={i}>{renderInline(stripLeadingMarks(heading))}</h3>
        }
        if (trimmed.startsWith('- ')) {
          return (
            <p key={i}>
              <span aria-hidden="true">— </span>
              {renderInline(stripLeadingMarks(trimmed.slice(2)))}
            </p>
          )
        }
        return <p key={i}>{renderInline(stripLeadingMarks(trimmed))}</p>
      })}
    </div>
  )
}
