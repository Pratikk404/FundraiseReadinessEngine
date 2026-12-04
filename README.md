<div align="center">

<img src="docs/logo.svg" alt="FundraiseReady — compliance diagnostic" width="440" />

# 📊 Fundraise Readiness Engine

**Score your startup's fundraise readiness before an investor does.**

Upload a cap table and get the gaps: dilution, DPIIT, allotment provenance, ESOP, share classes, valuation and FEMA.

![Java](https://img.shields.io/badge/Java-17-ED8B00?style=for-the-badge&logo=openjdk&logoColor=white)
![Spring Boot](https://img.shields.io/badge/Spring_Boot-4.0-6DB33F?style=for-the-badge&logo=springboot&logoColor=white)
![React](https://img.shields.io/badge/React-19-61DAFB?style=for-the-badge&logo=react&logoColor=white)
![Vite](https://img.shields.io/badge/Vite-8-646CFF?style=for-the-badge&logo=vite&logoColor=white)
![Tailwind](https://img.shields.io/badge/Tailwind-4-06B6D4?style=for-the-badge&logo=tailwindcss&logoColor=white)
![Node.js](https://img.shields.io/badge/Node.js-20-339933?style=for-the-badge&logo=node.js&logoColor=white)
![PostgreSQL](https://img.shields.io/badge/PostgreSQL-16-4169E1?style=for-the-badge&logo=postgresql&logoColor=white)
![MongoDB](https://img.shields.io/badge/MongoDB-7-47A248?style=for-the-badge&logo=mongodb&logoColor=white)
![Redis](https://img.shields.io/badge/Redis-7-DC382D?style=for-the-badge&logo=redis&logoColor=white)
![Docker](https://img.shields.io/badge/Docker-24-2496ED?style=for-the-badge&logo=docker&logoColor=white)
![GitHub Actions](https://img.shields.io/badge/GitHub_Actions-CI-2088FF?style=for-the-badge&logo=githubactions&logoColor=white)
![Swagger](https://img.shields.io/badge/Swagger-OpenAPI-85EA2D?style=for-the-badge&logo=swagger&logoColor=white)
![Stripe](https://img.shields.io/badge/Stripe-Payments-635BFF?style=for-the-badge&logo=stripe&logoColor=white)
![Rules](https://img.shields.io/badge/rules-7-8B5CF6?style=for-the-badge&logo=checkmarx&logoColor=white)
![Tests](https://img.shields.io/badge/tests-84_passing-2EA043?style=for-the-badge&logo=githubactions&logoColor=white)
![Migrations](https://img.shields.io/badge/Flyway-Postgres-CB3837?style=for-the-badge&logo=flyway&logoColor=white)

</div>

---

A document-driven compliance diagnostic for early-stage Indian startups. Founders upload actual legal and financial documents (cap table, incorporation cert, board resolutions, financial statements), and the system parses, cross-validates, and scores them against a rules engine that encodes the specific failure patterns investors flag during diligence.

## 🧭 Why This Exists

Existing fundraise-readiness tools are self-report questionnaires — founders answer questions about themselves and receive a score based on their own word. Cap-table platforms (Carta, Qapita) manage ownership records but don't verify compliance.

This tool does the opposite: it ingests real documents and checks them against the regulatory patterns that kill deals in Indian startup diligence — dilution math that doesn't sum to 100%, missing DPIIT recognition, informal ESOP promises, inconsistent share classes, and unaligned valuations.

## ✅ What It Checks

| Rule | What It Catches |
|------|----------------|
| 📊 **Dilution Sum** | Total equity across all events doesn't sum to 100% |
| 🏛️ **Startup Status & DPIIT** | Startup window expired or recognition missing — lost s.140/ESOP reliefs, plus possible angel tax exposure on rounds priced before 1 April 2024 |
| 📜 **Allotment Provenance** | An allotment with no board authority, no receipt of funds, a late PAS-3 or MGT-14, or a filing dated out of order |
| 👥 **ESOP Consistency** | Informal grants, pool overflow, promoter/>10% grants without DPIIT cover, vesting under a year |
| 🧩 **Share Class Consistency** | A class declared but never issued, or shares issued under a class the documents never authorised |
| 💰 **Valuation Consistency** | A priced round with a zero or negative price, or implausibly small consideration |
| 🛂 **FEMA (FC-GPR)** | Shares issued to a non-resident without an on-time FC-GPR filing |

`Dilution Sum` and `Allotment Provenance` share the cap table category; FEMA carries its own.

The chain-of-title check reads up to eight optional facts per allotment — board resolution, special resolution, funds received, PAS-3, MGT-14, register entry, FC-GPR and investor residency. They arrive as extra cap-table columns (`Board Resolution Date`, `PAS-3 Date`, `Non Resident`, …) or through document upload. Where a date is missing the rule abstains rather than failing, and the report lists it under Coverage.

Every run also reports its **coverage**: which rules ran, and which could not check the data they needed. A rule that lacks the evidence abstains (`INSUFFICIENT_EVIDENCE`) instead of passing silently, and the report lists what was not checked — so an absence of findings is never mistaken for a clean bill of health.

Each finding comes with **fix-it guidance**: why it matters, step-by-step fix instructions, what good looks like, effort level (quick fix / moderate / needs advisor), and related cases from other companies.

## 🏗️ Architecture

```mermaid
flowchart TD
    UI["React 19 SPA<br/>Vite · Tailwind · React Query"]

    subgraph API["Spring Boot 4 API · :8080"]
        SEC["JWT filter<br/>authentication + ownership checks"]
        CTRL["REST controllers<br/>auth · profile · companies · documents<br/>compliance · admin · Stripe"]
        SVC["Services<br/>auth · documents · compliance · gap report<br/>PDF export · Stripe · email · admin"]
        RULES["Rules engine<br/>7 rules · per-rule coverage<br/>weighted category scoring"]
    end

    PG[("PostgreSQL 16<br/>users · companies · documents<br/>equity events · findings · scores")]
    LLM["LLM API<br/>report narrative<br/>(deterministic fallback)"]
    STRIPE["Stripe<br/>checkout + webhooks"]
    SMTP["SMTP<br/>verification · resets · alerts"]

    UI -->|"HTTPS / JSON"| SEC --> CTRL --> SVC --> RULES
    SVC --> PG
    SVC -.-> LLM
    SVC -.-> STRIPE
    SVC -.-> SMTP

    subgraph WORKER["Node 20 document worker · standalone"]
        BULL["BullMQ consumer<br/>queue: document-processing"]
        EXTRACT["pdf-parse<br/>regex entity extraction"]
        MONGO[("MongoDB 7<br/>parsed_documents<br/>extracted_entities")]
        BULL --> EXTRACT --> MONGO
    end

    REDIS[("Redis 7<br/>BullMQ queue backing")]
    BULL --- REDIS
    MONGO -.->|"POST /api/compliance/check<br/>(WORKER_TOKEN)"| SVC
```

**What runs where**

| Component | Port | Responsibility |
|---|---|---|
| React SPA | 3000 (nginx) / 5173 (dev) | Upload, dashboard, gap report, settings, pricing |
| Spring Boot API | 8080 | Auth, ownership checks, cap-table parsing, rules, scores, reports |
| PostgreSQL 16 | 5432 | Structured records: users, companies, equity events, documents, findings, scores |
| Node worker | 3001 (health) | Consumes `document-processing` jobs, extracts text with `pdf-parse`, writes to MongoDB |
| MongoDB 7 | 27017 | Raw document text and extracted entities per document |
| Redis 7 | 6339 → 6379 | BullMQ backing for the worker's queue |

**Upload and check path**

1. The SPA uploads to `/api/documents/upload/:companyId`; the API verifies the caller owns the company.
2. The file lands on disk under `app.upload.dir/<companyId>/` and a `Document` row is created as `PENDING`.
3. Cap tables are parsed synchronously (CSV/XLSX) into equity events and share classes in PostgreSQL.
4. `POST /api/compliance/check/:companyId` runs the rules engine over the stored facts, persists findings, coverage and scores, and returns the result.
5. The gap report composes the findings into a narrative (LLM when configured, deterministic summary otherwise) and can render a printable PDF.

> **Known gap:** the backend parses cap tables itself and does not publish to BullMQ, so the worker currently has no producer inside this repository. The worker path above describes what the worker does once a job arrives; wiring an enqueue on upload is still open work. Redis is likewise used only by the worker today, not by the Spring application.

## 🧰 Tech Stack

- **Backend:** Java 17 + Spring Boot 4.0.1 + Spring Security + Spring Data JPA
- **Frontend:** React 19 + Vite 8 + Tailwind CSS 4 + React Query
- **Worker:** Node.js 20 + Express + BullMQ + pdf-parse
- **Database:** PostgreSQL 16 (structured records) + MongoDB 7 (worker-side raw text and extracted entities)
- **Queue:** Redis 7 (BullMQ backing for the document worker)
- **Auth:** JWT (JSON Web Tokens) + email verification + password reset
- **Payments:** Stripe (checkout sessions, webhooks, subscription management)
- **API Docs:** OpenAPI/Swagger (springdoc-openapi)
- **Email:** Spring Mail (async notifications, verification, password reset)
- **Build:** Maven (backend), npm (frontend + worker)
- **DevOps:** Docker Compose, GitHub Actions CI, Railway (backend), Vercel (frontend)
- **Testing:** JUnit 5 (84 tests), Mockito
- **Migrations:** Flyway (PostgreSQL, `prod` profile only)
- **Design:** custom Coral design system — warm paper surfaces, letterpress controls (landing, dashboard, gap report)

## 🚀 Getting Started

### ⚙️ Toolchain note

Use JDK 17–25 for the backend. Lombok 1.18.42 does not yet support JDK 26/27, and the build fails with `ExceptionInInitializerError` on those versions.

### 💻 Option 1: Run Locally (H2 — No Docker)

```bash
git clone https://github.com/Pratikk404/FundraiseReadinessEngine.git
cd FundraiseReadinessEngine

# Backend
cd fundraise-backend
./mvnw spring-boot:run

# Frontend (new terminal)
cd ../fundraise-frontend
npm install && npm run dev
```

- Backend: `http://localhost:8080`
- Frontend: `http://localhost:5173`
- Swagger: `http://localhost:8080/swagger-ui.html`
- Test login: `pratik@test.com` / `test123`

### 🐳 Option 2: Docker Compose (Full Stack)

```bash
git clone https://github.com/Pratikk404/FundraiseReadinessEngine.git
cd FundraiseReadinessEngine
docker-compose up -d
```

| Service | URL |
|---------|-----|
| Frontend | http://localhost:3000 |
| Backend API | http://localhost:8080 |
| Swagger UI | http://localhost:8080/swagger-ui.html |
| Worker Health | http://localhost:3001/health |
| PostgreSQL | localhost:5432 |
| MongoDB | localhost:27017 |
| Redis | localhost:6339 |

### 🗄️ Database Migrations

Postgres schema is managed by Flyway and enabled only under the `prod` profile:

- `V1__baseline.sql` creates every table the entities map to, including the cap-table provenance columns and `rule_coverage`.
- `baseline-on-migrate` lets an existing pre-Flyway database adopt the baseline instead of failing.
- Dev and tests keep H2 with `create-drop`; no Flyway migrations are written for H2.
- Production runs `ddl-auto=validate`, so a migration that drifts from the entities fails at startup rather than at the first query.

The baseline is written against the entity model and has **not** yet been applied to a live Postgres instance.

## 🔌 API Endpoints

### 🔑 Authentication
| Method | Endpoint | Auth | Description |
|--------|----------|:----:|-------------|
| `POST` | `/api/auth/register` | — | Register new user (sends verification email) |
| `POST` | `/api/auth/login` | — | Login, get JWT token |
| `POST` | `/api/auth/verify-email` | — | Verify email with token from inbox |
| `POST` | `/api/auth/forgot-password` | — | Request password reset link |
| `POST` | `/api/auth/reset-password` | — | Set new password with reset token |

### 👤 Profile
| Method | Endpoint | Auth | Description |
|--------|----------|:----:|-------------|
| `GET` | `/api/profile` | ✅ | Get current user's profile |
| `PUT` | `/api/profile` | ✅ | Update name or email |
| `POST` | `/api/profile/change-password` | ✅ | Change password |

### Companies
| Method | Endpoint | Auth | Description |
|--------|----------|:----:|-------------|
| `GET` | `/api/companies` | ✅ | List user's companies |
| `GET` | `/api/companies/:id` | ✅ owner | Get company details |
| `POST` | `/api/companies` | ✅ | Create new company |
| `PUT` | `/api/companies/:id` | ✅ owner | Update company |
| `GET` | `/api/companies/:id/status` | ✅ owner | Status summary |

### 📄 Documents
| Method | Endpoint | Auth | Description |
|--------|----------|:----:|-------------|
| `POST` | `/api/documents/upload/:companyId` | ✅ owner | Upload document (multipart) |
| `GET` | `/api/documents/company/:companyId` | ✅ owner | List company documents |
| `GET` | `/api/documents/:id` | ✅ owner | Get document details |

### ⚖️ Compliance
| Method | Endpoint | Auth | Description |
|--------|----------|:----:|-------------|
| `POST` | `/api/compliance/check/:companyId` | ✅ | Run full check — findings, scores, coverage, rule versions |
| `GET` | `/api/compliance/findings/:companyId` | ✅ | Get findings (optional `?category=` filter) |
| `GET` | `/api/compliance/scores/:companyId` | ✅ | Get latest readiness scores |
| `GET` | `/api/compliance/scores/:companyId/history` | ✅ | Score history (before/after) |
| `PUT` | `/api/compliance/findings/:id/resolve` | ✅ | Mark finding as resolved |
| `GET` | `/api/compliance/report/:companyId` | ✅ | Gap report with coverage section (LLM-powered) |
| `GET` | `/api/compliance/report/:companyId/pdf` | ✅ | Printable HTML report |
| `GET` | `/api/compliance/guides` | ✅ | All fix-it guides |
| `GET` | `/api/compliance/guides/:ruleId` | ✅ | Fix guide for a specific rule |

### 💳 Stripe / Payments
| Method | Endpoint | Auth | Description |
|--------|----------|:----:|-------------|
| `POST` | `/api/stripe/checkout` | ✅ | Create Stripe checkout session |
| `POST` | `/api/stripe/webhook` | — | Handle Stripe webhook events |

### 🛡️ Admin
| Method | Endpoint | Auth | Description |
|--------|----------|:----:|-------------|
| `GET` | `/api/admin/stats` | ✅ admin | System stats (users, companies, findings) |

### 📚 API Documentation
| Method | Endpoint | Auth | Description |
|--------|----------|:----:|-------------|
| `GET` | `/swagger-ui.html` | — | Interactive Swagger UI |
| `GET` | `/v3/api-docs` | — | OpenAPI JSON spec |

## 🧪 Example: Run a Compliance Check

```bash
# 1. Login (test account seeded automatically)
TOKEN=$(curl -s -X POST http://localhost:8080/api/auth/login \
  -H "Content-Type: application/json" \
  -d '{"email":"pratik@test.com","password":"test123"}' \
  | grep -o '"token":"[^"]*"' | cut -d'"' -f4)

# 2. List companies
curl http://localhost:8080/api/companies \
  -H "Authorization: Bearer $TOKEN"

# 3. Run compliance check on a company
curl -X POST http://localhost:8080/api/compliance/check/<companyId> \
  -H "Authorization: Bearer $TOKEN"

# 4. Get gap report
curl http://localhost:8080/api/compliance/report/<companyId> \
  -H "Authorization: Bearer $TOKEN"
```

## 🌱 Test Data

The app auto-seeds 5 synthetic companies on first run:

| Company | Known Issue |
|---------|-------------|
| CleanTech Solutions | No issues (baseline — complete provenance chain) |
| InnovateHub Technologies | Dilution sums to 94%; non-resident Seed round with a PAS-3 filed 70 days late and no FC-GPR on record |
| GreenEnergy India | Missing DPIIT recognition; no allotment provenance recorded (coverage gap) |
| EduLearn Platforms | 3 informal ESOP grants |
| FinServ Solutions | Inconsistent share classes |

**Test login:** `pratik@test.com` / `test123`

## 🎯 Extraction Accuracy

The rules are only as good as the facts fed to them, so accuracy is measured instead of assumed. Two harnesses run inside `./mvnw test`, write a report to `target/`, and assert floors so a regression fails the build.

| Harness | Fixtures | Measured |
|---------|----------|----------|
| `CapTableAccuracyTest` → `target/extraction-report.md` | 3 labelled cap tables (ISO dates, Indian digit grouping, messy real-world) | **54/56 fields (96.4%)** — round, shares and dates 7/7; instrument and price 6/7; share classes 10/10; 1 row of 8 skipped (12.5% abstention) |
| `FemaOrderAccuracyTest` → `target/fema-order-report.md` | 5 FC-GPR delay cases | **5/5 agree with the answer key** — flagged as late exactly when the delay exceeds 30 days, and the delay quoted in the finding matches the computed one |

The cap-table harness earned its keep on the first run: it showed that the documented `Total Shares (Class)` header matched no column alias, so share classes were silently dropped and the share-class rule had nothing to compare against. Both the CSV and XLSX paths now read it.

Known weaknesses are reported rather than hidden: an unrecognised instrument name maps to `COMMON`, a blank price becomes 0, and a row with no share count is skipped (counted as abstention).

The FEMA cases are **synthetic**, shaped like the tables in RBI compounding orders. No real orders were supplied, so 5/5 says the arithmetic and the threshold are right — not that the system has been validated on RBI documents. Add real orders to `src/test/resources/extraction/fema/orders.json` before quoting accuracy to anyone.

Run only the harnesses with `./mvnw test -Dtest='CapTableAccuracyTest,FemaOrderAccuracyTest'`.

## 🖥️ Frontend Pages

| Page | Route | Description |
|------|-------|-------------|
| Landing | `/` | Hero, problem, how it works, features, pricing |
| Pricing | `/pricing` | Standalone pricing page with Stripe checkout |
| Login | `/login` | Email/password login with forgot password link |
| Register | `/register` | Account creation with email verification |
| Verify Email | `/verify-email?token=` | Email verification confirmation |
| Forgot Password | `/forgot-password` | Request password reset link |
| Reset Password | `/reset-password?token=` | Set new password |
| Dashboard | `/app` | Company cards, findings panel, compliance checks |
| Upload | `/app/upload/:companyId` | Drag-and-drop document upload |
| Gap Report | `/app/report/:companyId` | Severity breakdown, priority actions, PDF export |
| Settings | `/app/settings` | Profile editing, password change, plan display |
| Not Found | any unknown route | 404 page with links back to public pages |

Public pages ship with per-route titles, meta descriptions, canonical URLs, Open Graph tags, `FAQPage` structured data on Pricing, `BreadcrumbList` data in the app shell, plus `robots.txt` and `sitemap.xml` in `public/`.

## 🔒 Security Model

- Every company-scoped endpoint resolves the company and checks `company.owner == authenticated user`; `ADMIN` users may access any company. Unauthorized access returns `403`.
- Responses use DTOs. `User.password`, `verificationToken`, `resetToken`, and `resetTokenExpiry` are also `@JsonIgnore`d as defense in depth.
- `/api/admin/**` requires `ROLE_ADMIN`. CORS is configured once in `SecurityConfig` (no per-controller `@CrossOrigin`).
- `SeedData` is disabled under the `prod` profile, and startup fails if `JWT_SECRET` is missing, shorter than 32 characters, or still a `change-me` placeholder.

## 📁 Project Structure

```
FundraiseReadinessEngine/
├── docker-compose.yml              # Full stack orchestration
├── Dockerfile                      # Root-level build for Railway
├── railway.json                    # Railway deployment config
├── SPEC_v2.md                      # Technical specification
├── PRODUCT_ROADMAP.md              # Build plan
│
├── fundraise-backend/              # Spring Boot API
│   ├── Dockerfile
│   ├── pom.xml
│   └── src/
│       ├── main/java/com/fundraise/engine/
│       │   ├── config/             # Security, CORS, OpenAPI, RateLimit, Stripe
│       │   ├── controller/         # REST endpoints (Auth, Profile, Company, Compliance, Document, Admin, Stripe)
│       │   ├── dto/                # Request/response DTOs
│       │   ├── entity/             # JPA entities (User with plan/verification, Company, etc.)
│       │   ├── repository/         # Spring Data repos
│       │   ├── rules/              # 7 compliance rules + per-rule assessment
│       │   ├── security/           # JWT filter + util
│       │   └── service/            # Business logic (Auth, Profile, Company, Compliance, Document, Email, Admin, GapReport, PdfExport, Stripe)
│       │       └── parser/         # CSV/XLSX parser
│       └── test/                   # 56 tests (unit + E2E + authorization)
│
├── fundraise-frontend/             # React dashboard
│   ├── Dockerfile
│   ├── nginx.conf
│   └── src/
│       ├── components/             # Layout, ScoreChart, Seo
│       ├── hooks/                  # useAuth
│       ├── lib/                    # API client, SEO route metadata, FAQ content
│       └── pages/                  # Landing, Login, Register, VerifyEmail, ForgotPassword, ResetPassword, Dashboard, Upload, GapReport, Settings, Pricing
│
└── fundraise-worker/               # Node.js document processor
    ├── Dockerfile
    └── src/
        ├── worker.js               # BullMQ job processor
        └── health.js               # Health endpoint
```

## 🌍 Environment Variables

### Backend (Production)

| Variable | Description | Default |
|----------|-------------|---------|
| `DATABASE_URL` | PostgreSQL connection string | `jdbc:postgresql://localhost:5432/fundraise_db` |
| `DB_USERNAME` | PostgreSQL username | `fundraise` |
| `DB_PASSWORD` | PostgreSQL password | `fundraise123` |
| `JWT_SECRET` | **Required.** Unique JWT signing secret, at least 32 characters. Startup fails without it. | — |
| `CORS_ALLOWED_ORIGINS` | Comma-separated allowed origins | `https://fundraise-frontend.vercel.app` |
| `APP_FRONTEND_URL` | Frontend URL for email links | `http://localhost:5173` |
| `STRIPE_SECRET_KEY` | Stripe API secret key | — |
| `STRIPE_PRO_PRICE_ID` | Stripe price ID for Pro plan | — |
| `STRIPE_ADVISOR_PRICE_ID` | Stripe price ID for Advisor plan | — |
| `STRIPE_WEBHOOK_SECRET` | Stripe webhook signing secret | — |
| `EMAIL_ENABLED` | Enable email sending | `false` |
| `MAIL_HOST` | SMTP server host | — |
| `MAIL_PORT` | SMTP server port | `587` |
| `MAIL_USERNAME` | SMTP username | — |
| `MAIL_PASSWORD` | SMTP password | — |

### 🤖 Worker

| Variable | Description | Default |
|----------|-------------|---------|
| `REDIS_URL` | Redis connection string | `redis://localhost:6379` |
| `MONGO_URL` | MongoDB connection string | `mongodb://fundraise:fundraise123@localhost:27017/...` |
| `MONGO_DB` | MongoDB database name | `fundraise_docs` |
| `BACKEND_URL` | Spring Boot base URL | `http://localhost:8080` |
| `WORKER_TOKEN` | JWT used for the backend compliance callback. Must belong to a company owner or an ADMIN. Leave empty to skip the callback. | — |

### 🎨 Frontend

The frontend uses Vite and reads API base URL from the proxy config. No additional env vars are needed for local development.

| Variable | Description | Default |
|----------|-------------|---------|
| `VITE_SITE_URL` | Absolute site origin used for canonical URLs | `https://fundraise-frontend.vercel.app` |

## 🗺️ Roadmap

- [x] **Phase 0:** Backend scaffold, 5 rules, seed data, auth
- [x] **Phase 1:** Unit tests, document upload, CSV/XLSX cap table parser
- [x] **Phase 2:** React dashboard, gap report, PDF export, score history
- [x] **Phase 3:** Node.js worker, Docker Compose full stack
- [x] **Phase 4:** Landing page, marketing, CI/CD
- [x] **Phase 5:** Rate limiting, security hardening
- [x] **Phase 6:** Swagger/OpenAPI docs, email notifications, admin dashboard
- [x] **Phase 7:** Email verification, password reset, profile settings, Stripe pricing
- [x] **Phase 8:** Fix-it guidance system (per-finding step-by-step fix instructions, effort levels, related cases)
- [x] **Phase 8.5:** Security hardening — ownership checks, DTO-only responses, admin role guard, prod-safe seeding and JWT validation
- [x] **Phase 8.8:** Chain of title — per-allotment authority, money, filing and register dates with PAS-3/MGT-14 deadline checks; FEMA FC-GPR timing; ESOP promoter, vesting and scheme checks; new document types (PAS-3, MGT-14, FC-GPR, SH-6, valuation report, DPIIT certificate, ESOP scheme)
- [x] **Phase 8.9:** Production migrations (Flyway baseline for Postgres) and measured extraction accuracy — field-level cap-table harness, FC-GPR delay harness, and fix-it guides for the two new rules
- [x] **Phase 8.7:** Honest output — per-rule pass/fail/abstain outcomes, a persisted coverage section in the report and PDF, weighted category scoring, and corrected DPIIT (post-abolition), share-class, and valuation rules
- [x] **Phase 8.6:** Reliability and SEO pass — latest-per-category score queries, repaired document worker, enforced CI checks, per-route metadata/sitemap/404 page, lazy-loaded routes, and empty-state fixes for upload/dashboard/report
- [ ] **Phase 9:** Deploy to Railway (backend) + Vercel (frontend) — migrations are in place; still needs the production database URL and a first live Postgres run

Document uploads now write to an absolute `app.upload.dir/<companyId>/` path, and the dashboard distinguishes “Not checked yet” from a genuinely clean company.

See `PRODUCT_ROADMAP.md` for the full build plan.

---

*Built by [Pratik Kalambe](https://github.com/Pratikk404) — Document-driven compliance diagnostic for Indian startups.*
