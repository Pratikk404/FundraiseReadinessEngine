import { useState } from 'react'
import { Link } from 'react-router-dom'
import { useQuery, useMutation, useQueryClient } from '@tanstack/react-query'
import { companyAPI, complianceAPI } from '../lib/api'
import ScoreChart from '../components/ScoreChart'
import { SkeletonDashboard } from '../components/ui/Skeleton'

const DPIIT_LABEL = {
  RECOGNIZED: { label: 'recognised', tone: 'clear' },
  NOT_RECOGNIZED: { label: 'not recognised', tone: 'warning' },
  UNKNOWN: { label: 'unknown', tone: 'info' },
}

const SEVERITY_TONE = { CRITICAL: 'critical', WARNING: 'warning', INFO: 'info' }

export default function Dashboard() {
  const queryClient = useQueryClient()
  const [selectedCompany, setSelectedCompany] = useState(null)
  const [showCreateModal, setShowCreateModal] = useState(false)
  const [newCompany, setNewCompany] = useState({ name: '', incorporationDate: '', dpiitStatus: 'UNKNOWN' })

  const { data: companies, isLoading } = useQuery({
    queryKey: ['companies'],
    queryFn: () => companyAPI.getMyCompanies().then(r => r.data),
  })

  const { data: findings } = useQuery({
    queryKey: ['findings', selectedCompany],
    queryFn: () => complianceAPI.getFindings(selectedCompany).then(r => r.data),
    enabled: !!selectedCompany,
  })

  const { data: scores } = useQuery({
    queryKey: ['scores', selectedCompany],
    queryFn: () => complianceAPI.getScores(selectedCompany).then(r => r.data),
    enabled: !!selectedCompany,
  })

  const runCheckMutation = useMutation({
    mutationFn: (companyId) => complianceAPI.runCheck(companyId),
    onSuccess: () => {
      queryClient.invalidateQueries({ queryKey: ['findings', selectedCompany] })
      queryClient.invalidateQueries({ queryKey: ['scores', selectedCompany] })
      queryClient.invalidateQueries({ queryKey: ['companies'] })
    },
  })

  const createCompanyMutation = useMutation({
    mutationFn: (data) => companyAPI.createCompany(data),
    onSuccess: () => {
      queryClient.invalidateQueries({ queryKey: ['companies'] })
      setShowCreateModal(false)
      setNewCompany({ name: '', incorporationDate: '', dpiitStatus: 'UNKNOWN' })
    },
  })

  if (isLoading) return <SkeletonDashboard />

  const companiesList = companies || []

  return (
    <div>
      <div className="c-head">
        <div>
          <h1>Companies</h1>
          <p className="c-sub">Run a check, then read what it found.</p>
        </div>
        <button type="button" onClick={() => setShowCreateModal(true)} className="btn btn--ink">
          New company
        </button>
      </div>

      {companiesList.length === 0 ? (
        <div className="c-empty">
          <h2>No companies yet</h2>
          <p>Create one and upload its cap table to run the first check.</p>
          <div className="c-empty-action">
            <button type="button" onClick={() => setShowCreateModal(true)} className="btn btn--ink">
              Create a company
            </button>
          </div>
        </div>
      ) : (
        <div className="c-table" role="table" aria-label="Your companies">
          <div className="c-row-head" role="row">
            <span role="columnheader">Company</span>
            <span role="columnheader">Incorporated</span>
            <span role="columnheader">DPIIT</span>
            <span role="columnheader">Last check</span>
            <span role="columnheader" className="c-actions">Actions</span>
          </div>

          {companiesList.map((company) => {
            const dpiit = DPIIT_LABEL[company.dpiitStatus] || DPIIT_LABEL.UNKNOWN
            const selected = selectedCompany === company.id

            return (
              <div
                key={company.id}
                role="row"
                tabIndex={0}
                data-selected={selected ? 'true' : undefined}
                onClick={() => setSelectedCompany(selected ? null : company.id)}
                onKeyDown={(event) => {
                  if (event.key === 'Enter' || event.key === ' ') {
                    event.preventDefault()
                    setSelectedCompany(selected ? null : company.id)
                  }
                }}
                className="c-row"
                aria-label={`${company.name}, ${selected ? 'selected' : 'select to see findings'}`}
              >
                <div role="cell">
                  <div className="c-co-name">{company.name}</div>
                </div>

                <div className="c-cell fig" role="cell">
                  {company.incorporationDate
                    ? new Date(company.incorporationDate).toLocaleDateString('en-IN', {
                        day: '2-digit', month: 'short', year: 'numeric',
                      })
                    : '—'}
                </div>

                <div className="c-cell" role="cell">
                  <span className="c-tag" data-tone={dpiit.tone}>{dpiit.label}</span>
                </div>

                <div className="c-cell" role="cell">
                  {!company.lastCheckedAt ? (
                    <span className="c-tag">not checked yet</span>
                  ) : (
                    <span className="c-find-meta">
                      {company.criticalFindings > 0 && (
                        <span className="c-tag" data-tone="critical">{company.criticalFindings} critical</span>
                      )}
                      {company.warningFindings > 0 && (
                        <span className="c-tag" data-tone="warning">{company.warningFindings} warnings</span>
                      )}
                      {company.criticalFindings === 0 && company.warningFindings === 0 && (
                        <span className="c-tag" data-tone="clear">all clear</span>
                      )}
                    </span>
                  )}
                </div>

                <div className="c-actions" role="cell">
                  <Link
                    to={`/app/upload/${company.id}`}
                    onClick={(e) => e.stopPropagation()}
                    className="c-link"
                  >
                    Upload
                  </Link>
                  <Link
                    to={`/app/report/${company.id}`}
                    onClick={(e) => e.stopPropagation()}
                    className="c-link"
                  >
                    Report
                  </Link>
                  <button
                    type="button"
                    onClick={(e) => {
                      e.stopPropagation()
                      runCheckMutation.mutate(company.id)
                    }}
                    disabled={runCheckMutation.isPending}
                    className="c-link c-link--primary"
                  >
                    {runCheckMutation.isPending ? 'Running…' : 'Run check'}
                  </button>
                </div>
              </div>
            )
          })}
        </div>
      )}

      {selectedCompany && (
        <section className="c-detail" aria-label="Findings for the selected company">
          <div>
            <ScoreChart companyId={selectedCompany} />
          </div>

          <div className="stock c-panel">
            <div className="c-panel-head">
              <h2>Findings</h2>
            </div>
            {scores && scores.length > 0 && (
              <p className="c-note" style={{ marginTop: 'var(--space-xs)' }}>
                {scores.map((s) => `${s.category.replace(/_/g, ' ').toLowerCase()} ${s.score}%`).join(' · ')}
              </p>
            )}

            {!findings || findings.length === 0 ? (
              <div className="c-block-empty">
                <p className="c-action-text">No findings recorded.</p>
                <p className="c-note">Run a check to fill this in.</p>
              </div>
            ) : (
              <ul className="c-actions-list">
                {findings.map((finding) => (
                  <li key={finding.id}>
                    <span className="c-action-num fig">
                      {finding.resolved ? 'done' : 'open'}
                    </span>
                    <div>
                      <div className="c-find-meta">
                        <span className="c-tag" data-tone={SEVERITY_TONE[finding.severity]}>
                          {finding.severity.toLowerCase()}
                        </span>
                        <span className="c-note fig">{finding.ruleId}</span>
                        {!finding.resolved && (
                          <button
                            type="button"
                            onClick={() => {
                              complianceAPI.resolveFinding(finding.id).then(() => {
                                queryClient.invalidateQueries({ queryKey: ['findings', selectedCompany] })
                                queryClient.invalidateQueries({ queryKey: ['companies'] })
                              })
                            }}
                            className="c-link"
                          >
                            Resolve
                          </button>
                        )}
                      </div>
                      <p className="c-action-text">{finding.description}</p>
                    </div>
                  </li>
                ))}
              </ul>
            )}
          </div>
        </section>
      )}

      {showCreateModal && (
        <div
          className="c-overlay"
          role="presentation"
          onClick={() => setShowCreateModal(false)}
        >
          <div
            className="stock c-modal"
            role="dialog"
            aria-modal="true"
            aria-labelledby="create-company-title"
            onClick={(e) => e.stopPropagation()}
          >
            <h2 id="create-company-title">New company</h2>
            <form
              onSubmit={(e) => {
                e.preventDefault()
                createCompanyMutation.mutate(newCompany)
              }}
            >
              <div className="c-field">
                <label htmlFor="company-name">Company name</label>
                <input
                  id="company-name"
                  type="text"
                  required
                  value={newCompany.name}
                  onChange={(e) => setNewCompany({ ...newCompany, name: e.target.value })}
                  placeholder="My Startup Pvt Ltd"
                />
              </div>

              <div className="c-field">
                <label htmlFor="company-inc">Incorporation date</label>
                <input
                  id="company-inc"
                  type="date"
                  value={newCompany.incorporationDate}
                  onChange={(e) => setNewCompany({ ...newCompany, incorporationDate: e.target.value })}
                />
              </div>

              <div className="c-field">
                <label htmlFor="company-dpiit">DPIIT status</label>
                <select
                  id="company-dpiit"
                  value={newCompany.dpiitStatus}
                  onChange={(e) => setNewCompany({ ...newCompany, dpiitStatus: e.target.value })}
                >
                  <option value="UNKNOWN">Unknown</option>
                  <option value="RECOGNIZED">Recognised</option>
                  <option value="NOT_RECOGNIZED">Not recognised</option>
                </select>
              </div>

              <div className="c-modal-actions">
                <button
                  type="button"
                  onClick={() => setShowCreateModal(false)}
                  className="btn btn--card"
                  style={{ flex: 1 }}
                >
                  Cancel
                </button>
                <button
                  type="submit"
                  disabled={createCompanyMutation.isPending}
                  className="btn btn--ink"
                  style={{ flex: 1 }}
                >
                  {createCompanyMutation.isPending ? 'Creating…' : 'Create'}
                </button>
              </div>
            </form>
          </div>
        </div>
      )}
    </div>
  )
}
