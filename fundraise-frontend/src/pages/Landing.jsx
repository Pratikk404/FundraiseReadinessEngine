import { Link } from 'react-router-dom'

const CHECKS = [
  { name: 'Dilution sum', note: 'Total equity across every round reaches 100%, not 94%.' },
  { name: 'Allotment provenance', note: 'Board authority, funds received, PAS-3 and MGT-14 dates, register entry.' },
  { name: 'Startup status and DPIIT', note: 'Recognition, the reliefs it unlocks, and angel tax exposure on rounds priced before April 2024.' },
  { name: 'ESOP consistency', note: 'Informal grants, pool overflow, promoter grants without cover, vesting under a year.' },
  { name: 'Share classes', note: 'A class declared but never issued, or shares issued under a class the documents never authorised.' },
  { name: 'Valuation', note: 'A priced round with no real consideration behind it.' },
  { name: 'FEMA FC-GPR', note: 'A non-resident subscription with no filing inside 30 days of allotment.' },
]

const STEPS = [
  { title: 'Upload', note: 'Your cap table as CSV or XLSX, plus incorporation papers, board resolutions and valuation reports.' },
  { title: 'Parse', note: 'Equity events, share classes, ESOP grants and the dates behind each allotment are read out of the files.' },
  { title: 'Check', note: 'Seven rules run against the parsed facts. A rule without the evidence it needs abstains instead of passing.' },
  { title: 'Report', note: 'A readiness score, the findings by severity, and a fix for each one with an effort estimate.' },
]

const PLANS = [
  { name: 'Free', price: '₹0', features: 'One company, basic checks, readiness score' },
  { name: 'Pro', price: '₹999', features: 'Unlimited companies, PDF gap reports, fix-it guidance, score history' },
  { name: 'Advisor', price: '₹4,999', features: 'Everything in Pro, multiple client companies, white-label reports' },
]

export default function Landing() {
  return (
    <div className="landing">
      <header className="wrap">
        <nav className="landing-nav" aria-label="Main">
          <Link to="/" className="mark">
            <span className="mark-glyph" aria-hidden="true">FR</span>
            <span className="mark-name">FundraiseReady</span>
          </Link>
          <div className="nav-side">
            <Link to="/login" className="nav-link">Log in</Link>
            <Link to="/register" className="btn btn--ink">Get started free</Link>
          </div>
        </nav>
      </header>

      <main>
        <section className="hero">
          <div className="wrap hero-grid">
            <div className="hero-head">
              <h1>Know your fundraise readiness.</h1>
              <p className="hero-sentence">
                Upload your cap table and see the gaps an investor would find.
              </p>
              <div className="hero-actions">
                <Link to="/register" className="btn btn--ink">Start free</Link>
                <a href="#how-it-works" className="btn btn--card">How it works</a>
              </div>
              <p className="hero-note">No credit card. One company on the free plan.</p>
            </div>

            <div className="stage">
              <article className="sheet" aria-label="Sample gap report">
                <div className="sheet-head">
                  <span>Gap report</span>
                  <span className="fig">07 checks</span>
                </div>
                <h2 className="sheet-title">InnovateHub Technologies</h2>
                <p className="sheet-sub">Seed round, allotted 1 March 2024</p>

                <ul className="rows">
                  <li className="row">
                    <span className="row-name">Allotment provenance</span>
                    <span className="tag">critical</span>
                    <span className="row-note">PAS-3 filed 70 days after allotment; the private-placement limit is 15.</span>
                  </li>
                  <li className="row">
                    <span className="row-name">FEMA FC-GPR</span>
                    <span className="tag">warning</span>
                    <span className="row-note">No FC-GPR on record; the 30-day window closed on 31 March 2024.</span>
                  </li>
                  <li className="row">
                    <span className="row-name">Dilution sum</span>
                    <span className="tag">critical</span>
                    <span className="row-note">Issued equity sums to 94% of authorised shares, not 100%.</span>
                  </li>
                </ul>

                <div className="sheet-foot">
                  <span className="pressed">Not ready</span>
                  <span className="score">
                    <span className="score-value">78.75</span>
                    <span className="score-label"> / 100</span>
                  </span>
                </div>
              </article>

              <aside className="slip" aria-label="Sample coverage">
                <p className="slip-title">Checks run</p>
                <p className="slip-figure">7 / 7</p>
                <p className="slip-note">Every rule had the data it needed.</p>
              </aside>
            </div>
          </div>
        </section>

        <section className="section" id="checks">
          <div className="wrap">
            <h2>What the report checks</h2>
            <p className="lede" style={{ marginTop: 'var(--space-md)' }}>
              Seven checks, each one a failure investors test for. The rules are written against Indian
              company law and FEMA, not a generic checklist.
            </p>
            <div className="ledger">
              {CHECKS.map((check, index) => (
                <div className="check" key={check.name}>
                  <span className="check-num fig">{String(index + 1).padStart(2, '0')}</span>
                  <div>
                    <h3 className="check-name">{check.name}</h3>
                    <p className="check-note">{check.note}</p>
                  </div>
                </div>
              ))}
            </div>
          </div>
        </section>

        <section className="section section--rule" id="how-it-works">
          <div className="wrap">
            <h2>Four steps, one report.</h2>
            <ol className="steps">
              {STEPS.map((step, index) => (
                <li className="step" key={step.title}>
                  <span className="step-num fig">{String(index + 1).padStart(2, '0')}</span>
                  <h3>{step.title}</h3>
                  <p>{step.note}</p>
                </li>
              ))}
            </ol>
          </div>
        </section>

        <section className="board" id="pricing">
          <div className="wrap board-grid">
            <div>
              <h2>One price for a round you can defend.</h2>
              <div className="price-row">
                <span className="price">₹999</span>
                <span className="price-unit">/ month</span>
              </div>
              <p className="board-note">
                Pro covers unlimited companies, PDF gap reports, fix-it guidance and score history.
                The free plan runs basic checks on one company.
              </p>
            </div>

            <div>
              <ul className="plan-list">
                {PLANS.map((plan) => (
                  <li className="plan" key={plan.name}>
                    <span className="plan-name">{plan.name}</span>
                    <span className="plan-price">{plan.price}</span>
                    <span className="plan-features">{plan.features}</span>
                  </li>
                ))}
              </ul>
              <div className="plan-action">
                <Link to="/register" className="btn btn--card">Start free</Link>
                <Link to="/pricing" className="board-link">See all plans and FAQ</Link>
              </div>
            </div>
          </div>
        </section>

        <section className="section">
          <div className="wrap">
            <div className="letter">
              <h2>Ready to know your fundraise readiness?</h2>
              <p>Create a free account, upload a cap table, and read the same report an investor would.</p>
              <div className="letter-action">
                <Link to="/register" className="btn btn--ink">Start free</Link>
              </div>
            </div>
          </div>
        </section>
      </main>

      <footer className="mast">
        <div className="wrap">
          <div className="mast-top">
            <Link to="/" className="mark">
              <span className="mark-glyph" aria-hidden="true">FR</span>
              <span className="mark-name">FundraiseReady</span>
            </Link>
            <p className="mast-tagline">
              Document-driven compliance diagnostic for Indian startups preparing to fundraise.
            </p>
          </div>
          <nav aria-label="Footer" className="mast-nav">
            <Link to="/pricing">Pricing</Link>
            <a href="#how-it-works">How it works</a>
            <Link to="/login">Log in</Link>
            <Link to="/register">Create free account</Link>
          </nav>
          <p className="mast-fine">© 2026 FundraiseReady. Built for DPIIT-registered startups.</p>
        </div>
      </footer>
    </div>
  )
}
