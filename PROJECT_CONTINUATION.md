# Campus Lost & Found Web — Project Continuation & Preservation Guide

> **Status:** `ON_HOLD` (paused voluntarily on `2026-12-28` so the developer can focus on other placement projects).  
> **Resume trigger:** Wait for explicit developer approval before resuming development, modifying source code, or pushing changes.  
> **Security notice:** This document contains **zero** passwords, JWT secrets, Bearer tokens, or personal authentication credentials. Only environment variable **names** and placeholders are referenced.

---

## Quick Snapshot

| Field | Value |
| :--- | :--- |
| **Project Name** | Campus Lost & Found Web |
| **Status** | `ON_HOLD` |
| **Project Root** | `C:\Users\Yadesh\antigravity\CampusLostFound-Web` |
| **Protected Original Eclipse Project** | `C:\Users\Yadesh\eclipse-workspace\CampusLostFound` (`HEAD` `244c959a426ced79ac294d9757c1afbcc6f1c68e`, untouched) |
| **GitHub Repository** | `https://github.com/yadesh-coder/CampusLostFound` |
| **Active Branch** | `web-app` (tracking `origin/web-app`, `0` ahead / `0` behind before adding this file) |
| **Current Commit Hash** | `233795726be04871de0b879a4892755d87af451f` (`security: remove hardcoded legacy database credentials`) |
| **Protected `main` Branch** | `4f556f41c1d5b5d2bbc896578287f280b381ddbc` (protected: force-push blocked, deletion restricted) |
| **Milestones Completed** | `8` of `8` (Milestones 1–8 functionally complete) |
| **Last Audited Overall Completion** | `90.05%` (Functional core ~`96%`, Interview readiness `90%`, Deployment readiness `25%`) |
| **Database** | Oracle Database 11g XE (`11.2.0.2.0`), service `XE`, schema `CAMPUS_LF`, port `1521` |
| **Default Dev Ports** | Backend `8081` (avoids Oracle HTTP listener on `8080`), Frontend `5173`, Oracle `1521` |

---

## A. Project Overview

- **Project Name:** Campus Lost & Found — Full-Stack Web Application.
- **Problem Statement:** Students and faculty frequently lose or find belongings on campus with no centralized, secure, searchable system to report items, discover likely matches, verify ownership claims, and prevent duplicate or unauthorized handoffs.
- **Main Objective:** Modernize the original Java/JDBC console application (`CampusLostFound`) into a secure, full-stack, role-based web application backed by Oracle Database 11g XE while keeping the original console repository completely intact.
- **Core Business Requirements:**
  1. Role-based access for `STUDENT`, `FACULTY`, and `ADMIN` (public registration restricted to `STUDENT`/`FACULTY`; `ADMIN` created administratively).
  2. Centralized Lost & Found reporting with optional validated image uploads and strict ownership checks.
  3. Searchable combined Lost/Found catalog with global database-level pagination and filtering.
  4. Advisory deterministic Lost↔Found matching (a match never transfers ownership automatically).
  5. Concurrency-safe ownership claim submission, withdrawal, and administrator approval/rejection.
  6. Administrator dashboard statistics, recent activity feed, and user activation/deactivation with lockout safeguards.
- **Intentionally Approved Exclusions (Do NOT treat as missing):**
  - No user role-modification API/UI.
  - No hard-delete endpoint for users (activate/deactivate only).
  - No separate `AUDIT_LOGS` table (recent activity derives from existing timestamps).
- **Implemented Features:**
  - Stateless JWT authentication, BCrypt hashing, active-account enforcement on every request.
  - Lost & Found report CRUD, atomic `ITEM` + report creation, owner/admin image upload & replacement with magic-byte validation, referenced-record delete protection (`409 Conflict`).
  - Combined Oracle 11g `UNION ALL` + `ROW_NUMBER()` search (keyword, type, category, location, status, date range, pagination, LIKE wildcard escaping).
  - Deterministic matching engine (`score 0–100`, threshold `40`, `50,000`-pair scan cap with truncation reporting, confirm/dismiss decisions preserved across rescans).
  - Complete claim workflow with deterministic row locking, self-claim/self-review/duplicate prevention, automatic rejection of competing `PENDING` claims, and privacy-safe DTOs.
  - Admin dashboard (users, items, lost/found reports, claims, matches, 6-source recent activity), user search/filter/pagination/details/activity counts, activate/deactivate with self-deactivation and last-active-admin protection.

---

## B. Technology Stack

| Layer | Technology / Dependency | Verified Version |
| :--- | :--- | :--- |
| **JDK** | Eclipse Temurin OpenJDK (`JAVA_HOME`) | `21.0.13.1+2` LTS |
| **Build Tool** | Apache Maven | `3.9.6` |
| **Backend Framework** | Spring Boot (`spring-boot-starter-parent`) | `3.3.13` |
| **Backend Modules** | `spring-boot-starter-web`, `security`, `validation`, `data-jpa`, `test`, `spring-security-test` | Managed by Boot `3.3.13` |
| **ORM / Dialect** | Hibernate (`hibernate-community-dialects`, `OracleLegacyDialect`) | `6.5.3.Final` |
| **Database Driver** | `com.oracle.ojdbc:ojdbc8` | `19.3.0.0` |
| **JWT Library** | `io.jsonwebtoken:jjwt-api`, `jjwt-impl`, `jjwt-jackson` | `0.12.6` |
| **Node.js / npm** | Node.js / npm | `v22.22.3` / `10.9.8` |
| **Frontend Framework** | `react`, `react-dom` | `^18.3.1` |
| **Routing / HTTP** | `react-router-dom`, `axios` | `^6.26.2`, `^1.7.7` |
| **Frontend Bundler** | `vite`, `@vitejs/plugin-react` | `^5.4.8` (`5.4.21` installed), `^4.3.2` |
| **E2E Testing** | `@playwright/test` | `^1.66.1` |
| **Database** | Oracle Database 11g XE (`XE` service, `CAMPUS_LF` schema) | `11.2.0.2.0` |
| **GitHub CLI** | `gh` (`C:\Program Files\GitHub CLI\gh.exe`) | `2.108.0` |

---

## C. System Architecture

### Backend Architecture
Standard layered Spring Boot REST API under `com.campus.lostfound`:
- `controller/` — 10 REST controllers handling HTTP routing, `@Valid` DTO validation, `@PreAuthorize` role enforcement, and `Authentication` principal extraction.
- `service/` — 9 transactional services containing business rules, ownership verification, row locking, file storage, matching logic, and search orchestration.
- `repository/` — 6 Spring Data JPA repositories + 2 native Oracle 11g query repositories (`SearchQueryRepository`, `AdminQueryRepository`).
- `entity/` — 6 JPA entity classes + 6 status/role enums mapped to `CAMPUS_LF` tables using Oracle sequences (`allocationSize = 1`).
- `dto/` — 24 Java record/class DTOs isolating persistence entities and enforcing response privacy (no `passwordHash`, no private emails/phones outside Admin User Management).
- `security/` — Stateless JWT filter chain, `BCryptPasswordEncoder`, `DaoAuthenticationProvider`, custom `401`/`403` JSON handlers.
- `exception/` — `GlobalExceptionHandler` mapping validation (`400`), auth (`401`/`403`), missing resources & unmapped routes (`404`), unsupported methods (`405`), conflicts (`409`), oversized uploads (`413`), and fallback errors (`500`) without leaking stack traces.
- `config/` — `AdminPasswordSetupRunner` (one-time CLI admin BCrypt setup runner) and `CorsConfig` (noted below for duplicate review).

### Frontend Architecture
React 18 SPA bundled with Vite (`frontend/src/`):
- `AuthContext.jsx` manages token storage (`localStorage` key `campus_lf_token`), `/auth/me` bootstrap on load, `login`, `register`, `logout`, and automatic session clearing on `401` responses (excluding login/register attempts).
- `ProtectedRoute.jsx` guards authenticated and role-restricted routes (`ADMIN`, `FACULTY`/`ADMIN`).
- `services/api.js` configures Axios with `VITE_API_BASE_URL` (default `http://localhost:8081/api`), Bearer header injection, and `401` interceptor.
- Feature API modules (`reportApi.js`, `searchApi.js`, `claimApi.js`, `adminApi.js`) cleanly wrap REST endpoints with zero mock data in production code.

### Authentication & Authorization Flow
1. `POST /api/auth/register` validates input via `RegisterRequest` (`fullName` regex `^[A-Za-z .'-]+$`, 10-digit `phone`, unique `email`/`username`), blocks `ADMIN` role, hashes password with BCrypt, persists `USERS` (`IS_ACTIVE = 1`), and returns a signed HS256 JWT (`jjwt 0.12.6`).
2. `POST /api/auth/login` authenticates username or email + password via `DaoAuthenticationProvider`; deactivated accounts receive `403 Forbidden`.
3. `JwtAuthenticationFilter` parses Bearer token on every request, loads the user via `CustomUserDetailsService`, and checks `userDetails.isEnabled()`. **Deactivating a user immediately rejects their existing JWT with `HTTP 401`.**
4. `POST /api/auth/logout` acknowledges stateless logout; client clears token and user state.

### Database Architecture
- 6 normalized Oracle 11g XE tables under dedicated least-privilege user `CAMPUS_LF` (never `SYSTEM` at runtime).
- `spring.jpa.hibernate.ddl-auto=none`, `spring.jpa.open-in-view=false`, `OracleLegacyDialect`.
- Uses Oracle `SEQUENCE` objects (`INCREMENT BY 1`, `NOCACHE`, `allocationSize = 1`), `NUMBER(1)` for booleans, and `<= 30`-character identifiers.
- Global pagination uses parameterized native `UNION ALL` + `ROW_NUMBER()` queries (Oracle 11g has no `OFFSET`/`FETCH`).

### API Communication
- Frontend Vite dev server proxies `/api` → `http://localhost:8081`, while Axios defaults to `VITE_API_BASE_URL || 'http://localhost:8081/api'`.
- Image URLs returned as `/api/uploads/<uuid>.<ext>` are resolved against the API origin via `resolveImageUrl()`.

### File Upload Mechanism (`FileStorageService`)
- Allowed extensions: `.jpg`, `.jpeg`, `.png`, `.webp` (5 MB max file, 6 MB max multipart request).
- Validates non-empty payload, extension allowlist, MIME type match, and **binary magic bytes** (`FF D8 FF`, PNG signature, `RIFF....WEBP`).
- Stores under UUIDv4 filename in `app.upload.dir` (`uploads` by default), prevents path traversal, and serves via `GET /api/uploads/{filename:.+}` with `Cache-Control: no-cache`.
- Uses transaction synchronization hooks so failed DB transactions delete newly uploaded files, and successful replacements/deletions remove obsolete files after commit.

### Matching Algorithm (`MatchingService`)
Deterministic scoring (`0–100`, minimum persisted threshold `40`, cap `MAX_SCAN_PAIRS = 50_000` with `truncated` flag):
- **Item name similarity:** `30` pts
- **Category exact match:** `25` pts
- **Description keyword overlap (stop words removed):** `20` pts
- **Location match:** `15` pts
- **Color match:** `5` pts
- **Brand match:** `5` pts
- Only eligible active/matched Lost (`ItemStatus.LOST`) and active Found (`ItemStatus.FOUND`) reports are paired.
- Duplicate pairs prevented by `UQ_MATCH_PAIR (LOST_ID, FOUND_ID)`.
- Existing `CONFIRMED` and `DISMISSED` decisions are **never overwritten** by refreshes or full scans.

### Claim Management Workflow (`ClaimService`)
- Authenticated non-owner submits a claim on an eligible `FOUND_REPORT` (optional linked `LOST_REPORT` owned by claimant).
- Self-claim and duplicate `PENDING` claim for the same found report return `409 Conflict`.
- Withdrawal (`DELETE /api/claims/{claimId}`) is restricted to claimant owner and `PENDING` status.
- Concurrency protection: scalar ID pre-fetch (`findFoundReportIdByClaimId`, `findLostReportIdByClaimId`) avoids stale Hibernate L1 cache before acquiring `PESSIMISTIC_WRITE` row locks in deterministic global order: **`FOUND_REPORTS` → `LOST_REPORTS`**.
- Approving one claim atomically updates `FOUND_REPORT` (`CLAIMED`), `ITEM` (`CLAIMED`), optional `LOST_REPORT` (`RESOLVED` / `ItemStatus.RETURNED`), and auto-rejects competing `PENDING` claims with note: `"Another claim for this item was approved."`
- Self-review by an admin who is also the claimant is blocked.

### Admin Management Workflow (`AdminDashboardService`, `AdminUserService`)
- `GET /api/admin/dashboard?activityLimit=10` (1–30) aggregates user, item, lost/found report, claim, and match counts plus a 6-source `UNION ALL` recent-activity feed (no email, phone, or password hash).
- `GET /api/admin/users` provides DB-level search (`q` with `ESCAPE '\'`), `role`, and `active` filtering plus pagination (`page`, `size` 1–50).
- `GET /api/admin/users/{userId}` returns full user details (email/phone visible to `ADMIN` only) and activity counts.
- `PATCH /api/admin/users/{userId}/status` locks active `ADMIN` rows in ascending `USER_ID` order before locking the target row, blocking self-deactivation (`409`) and last-active-admin deactivation (`409`).

---

## D. Project Directory Structure

```text
CampusLostFound-Web/
├── README.md                          # Needs refresh (still references Milestone 2 scaffold)
├── PLAYWRIGHT_TEST_REPORT.md          # Needs refresh (still references Milestone 5)
├── PROJECT_CONTINUATION.md            # This pause/preservation document
├── .gitignore                         # Excludes .env*, bin/, *.class, target/, uploads/, dist/, PW artifacts
├── database/
│   ├── README.md
│   ├── schema.sql                     # Oracle 11g XE DDL (6 seqs, 6 tables, constraints, 11 explicit indexes)
│   └── sample_data.sql                # Sample baseline data
├── docs/
│   ├── er-diagram.md                  # Mermaid ER diagram & relationship notes
│   └── LEGACY_README.md               # Preserved README from original main branch
├── backend/
│   ├── pom.xml                        # Spring Boot 3.3.13, Java 21, Hibernate 6.5.3, ojdbc8 19.3, JJWT 0.12.6
│   ├── .env.example                   # Placeholder env vars only
│   └── src/
│       ├── main/resources/application.properties
│       ├── main/java/com/campus/lostfound/
│       │   ├── CampusLostFoundApplication.java
│       │   ├── config/                # AdminPasswordSetupRunner, CorsConfig
│       │   ├── controller/            # 10 controllers (see below)
│       │   ├── dto/                   # 24 DTOs (see below)
│       │   ├── entity/                # 6 entities + 6 enums (see below)
│       │   ├── exception/             # GlobalExceptionHandler + 6 custom exceptions
│       │   ├── repository/            # 8 repositories (see below)
│       │   ├── security/              # SecurityConfig, JwtService, JwtAuthenticationFilter, CustomUserDetailsService, Rest*Handlers
│       │   └── service/               # 9 services (see below)
│       └── test/java/com/campus/lostfound/  # 20 test classes (104 tests total)
├── frontend/
│   ├── package.json / package-lock.json
│   ├── vite.config.js                 # Port 5173, proxy /api -> http://localhost:8081
│   ├── playwright.config.js           # Chromium, webServer auto-start, workers=1
│   ├── .env.example                   # VITE_API_BASE_URL placeholder
│   ├── src/
│   │   ├── main.jsx, App.jsx, App.css, index.css
│   │   ├── context/AuthContext.jsx
│   │   ├── components/                # ClaimCard, ItemReportForm, MatchCard, Navbar, ProtectedRoute, ReportCard
│   │   ├── pages/                     # 20 pages (see below)
│   │   └── services/                  # api.js, reportApi.js, searchApi.js, claimApi.js, adminApi.js
│   └── tests/                         # 8 Playwright specs (38 tests) + helpers/test-helpers.js
├── src/                               # Legacy console app source preserved from origin/main (DBUtil.java fixed)
└── bin/                               # Legacy compiled classes preserved from origin/main (DBUtil.class recompiled, ignored by .gitignore now)
```

### Complete Backend Source Inventory (79 main Java files)
- **Controllers (10):** `AdminController`, `AuthController`, `ClaimController`, `DbHealthController`, `FileController`, `FoundReportController`, `HealthController`, `LostReportController`, `MatchController`, `SearchController`.
- **Services (9):** `AdminDashboardService`, `AdminUserService`, `AuthService`, `ClaimService`, `FileStorageService`, `FoundReportService`, `LostReportService`, `MatchingService`, `SearchService`.
- **Repositories (8):** `AdminQueryRepository`, `ClaimRepository`, `FoundReportRepository`, `ItemMatchRepository`, `ItemRepository`, `LostReportRepository`, `SearchQueryRepository`, `UserRepository`.
- **Entities & Enums (12):** `Claim`, `ClaimStatus`, `FoundReport`, `FoundReportStatus`, `Item`, `ItemMatch`, `ItemStatus`, `LostReport`, `LostReportStatus`, `MatchStatus`, `Role`, `User`.
- **DTOs (24):** `AdminActivityItemResponse`, `AdminDashboardResponse`, `AdminUserDetailResponse`, `AdminUserPageResponse`, `AdminUserResponse`, `ApiErrorResponse`, `AuthResponse`, `ClaimCreateRequest`, `ClaimResponse`, `ClaimReviewRequest`, `FoundReportRequest`, `FoundReportResponse`, `ItemMatchResponse`, `LoginRequest`, `LostReportRequest`, `LostReportResponse`, `MatchScanSummaryResponse`, `MatchStatusUpdateRequest`, `RegisterRequest`, `ReportStatusUpdateRequest`, `SearchPageResponse`, `SearchResultItemResponse`, `UserProfileResponse`, `UserStatusUpdateRequest`.
- **Exceptions (7):** `GlobalExceptionHandler`, `ConflictException`, `DuplicateResourceException`, `FileTooLargeException`, `InvalidFileException`, `InvalidRoleException`, `ResourceNotFoundException`.
- **Security (6):** `CustomUserDetailsService`, `JwtAuthenticationFilter`, `JwtService`, `RestAccessDeniedHandler`, `RestAuthenticationEntryPoint`, `SecurityConfig`.
- **Config (2):** `AdminPasswordSetupRunner`, `CorsConfig`.

### Frontend Pages (20 files) & API Services (5 files)
- **Pages:** `HomePage`, `LoginPage`, `RegisterPage`, `DashboardPage`, `LostItemsPage`, `FoundItemsPage`, `ReportLostPage`, `ReportFoundPage`, `MyReportsPage`, `ReportDetailPage` (shared Lost/Found detail route), `SearchPage`, `MatchesPage`, `SubmitClaimPage`, `MyClaimsPage`, `ClaimReviewPage`, `AdminDashboardPage`, `AdminUsersPage`, `AdminUserDetailPage`, `AdminAreaPage`, `FacultyAreaPage`.
- **API Services:** `api.js`, `reportApi.js`, `searchApi.js`, `claimApi.js`, `adminApi.js`.
- **Tests (8 specs, 38 tests):** `auth.spec.js` (8), `lost-reports.spec.js` (2), `found-reports.spec.js` (2), `image-upload.spec.js` (2), `role-permissions.spec.js` (3), `search-matching.spec.js` (8), `claims.spec.js` (8), `admin-dashboard.spec.js` (5).

---

## E. Completed Milestones

| Milestone | Objective & Key Deliverables | Verification & Limitations |
| :--- | :--- | :--- |
| **M1 — Project Inspection** | Inspected original Eclipse JDBC repo, separated new web project into `CampusLostFound-Web`, preserved original README at `docs/LEGACY_README.md`. | Original Eclipse repo untouched (`244c959`). |
| **M2 — Environment & Scaffolding** | Installed Temurin JDK 21 (preserving Java 17 if present), scaffolded Spring Boot `3.3.13` (`8081`) + React 18 / Vite (`5173`) + `/api` proxy. | Health check & Maven/Vite builds verified. Duplicate `CorsConfig.java` remains (P3). |
| **M3 — Oracle 11g XE Database** | Dedicated least-privilege `CAMPUS_LF` user, `schema.sql`, `sample_data.sql`, `er-diagram.md`, `OracleLegacyDialect`, sequences `INC=1`. | Schema & baseline verified live. 3 seeded student accounts hold non-BCrypt placeholder hashes. |
| **M4 — Auth & RBAC** | `STUDENT`/`FACULTY`/`ADMIN` roles (`CK_USERS_ROLE` updated), BCrypt, JJWT `0.12.6`, `AuthController`, `AdminPasswordSetupRunner`, `AuthContext`, `ProtectedRoute`. | 27 Maven tests + live 3-role verification passed. JWT stored in `localStorage`. |
| **M5 — Lost & Found + Images** | Full CRUD, atomic `ITEM`+report transactions, ownership enforcement, 5 MB JPEG/PNG/WebP magic-byte upload, rollback/commit cleanup, `409` delete protection. | 47 Maven + 17/17 live Playwright tests passed. Local-disk storage only. |
| **M6 — Search & Matching** | Oracle 11g `UNION ALL` + `ROW_NUMBER()` global search pagination, `ESCAPE '\'`, deterministic scoring (`40` threshold, `50k` cap), `SearchPage`, `MatchesPage`, `MatchCard`, detail suggestions. | 66 Maven + 25/25 live Playwright tests passed. `color` filter not yet wired into search. |
| **M7 — Claim Management** | `Claim` entity/repo/DTOs/service/controller (7 endpoints), `FOUND_REPORTS → LOST_REPORTS` pessimistic lock order, competing-claim auto-reject, `SubmitClaimPage`, `MyClaimsPage`, `ClaimReviewPage`, `ClaimCard`. | 33/33 Playwright + live concurrency/security checks passed. 2 frontend helpers unused (`getClaimById`, `listClaimsForFoundReport`). |
| **M8 — Admin Dashboard & Users** | `AdminDashboardService`, `AdminUserService`, `AdminQueryRepository`, `AdminController`, `GlobalExceptionHandler` `404`/`405` handlers, `AdminDashboardPage`, `AdminUsersPage`, `AdminUserDetailPage`, `admin-dashboard.spec.js`. | `104/104` Maven + `38/38` live Playwright + `M8_PHASE_D_RESULT=PASS` (`2026-12-23`), incl. disposable-user `201`, deactivate `200`, JWT `401`, login `403`, reactivate `200`, cleanup. |

---

## F. Development Environment

### Required Software
- Eclipse Temurin JDK `21` (`JAVA_HOME` pointing to JDK 21)
- Apache Maven `3.9+`
- Node.js `22+` and npm `10+`
- Oracle Database 11g XE (`OracleServiceXE` + `OracleXETNSListener` running)
- Git + GitHub CLI (`gh`, optional)

### Environment Variables (Names Only — Never Commit Real Values)
**Backend** (template: `backend/.env.example`):
- `SERVER_PORT` (optional, default `8081`)
- `DB_URL` (optional, default `jdbc:oracle:thin:@localhost:1521:XE`)
- `DB_USERNAME` (default `campus_lf`)
- `DB_PASSWORD` (**required**)
- `JWT_SECRET` (**required**, minimum 32 bytes / 256 bits)
- `JWT_EXPIRATION_MS` (optional, default `3600000` = 1 hour)
- `CORS_ALLOWED_ORIGINS` (optional, default `http://localhost:5173`)
- `UPLOAD_DIR` (optional, default `uploads`)

**Frontend** (template: `frontend/.env.example`):
- `VITE_API_BASE_URL` (optional, default `http://localhost:8081/api`)

**Legacy Console App (`src/com/lostfound/util/DBUtil.java`)**:
- `DB_URL` (optional, default `jdbc:oracle:thin:@localhost:1521:XE`)
- `DB_USERNAME` (**required**)
- `DB_PASSWORD` (**required**)

### Startup & Verification Commands (Windows PowerShell 5.1)

```powershell
# 1. Refresh Java 21 JAVA_HOME / PATH if needed
$env:JAVA_HOME = [Environment]::GetEnvironmentVariable('JAVA_HOME','Machine')
$env:Path = [Environment]::GetEnvironmentVariable('Path','Machine') + ';' + [Environment]::GetEnvironmentVariable('Path','User')

# 2. Check Oracle services & port 1521
Get-Service OracleServiceXE, OracleXETNSListener
sqlplus -S / as sysdba  # Run: SELECT USER FROM DUAL; SELECT STATUS FROM V$INSTANCE;

# 3. Start Backend (port 8081) — supply secrets privately in this session only
$env:DB_URL      = "jdbc:oracle:thin:@localhost:1521:XE"
$env:DB_USERNAME = "campus_lf"
$env:DB_PASSWORD = "<enter_privately_via_Read-Host_-AsSecureString>"
$env:JWT_SECRET  = "<strong_random_secret_min_32_chars>"
cd C:\Users\Yadesh\antigravity\CampusLostFound-Web\backend
mvn spring-boot:run

# 4. Health checks
Invoke-RestMethod http://localhost:8081/api/health
Invoke-RestMethod http://localhost:8081/api/health/db

# 5. Start Frontend (port 5173) in a second terminal
cd C:\Users\Yadesh\antigravity\CampusLostFound-Web\frontend
npm.cmd run dev

# 6. Automated checks
cd C:\Users\Yadesh\antigravity\CampusLostFound-Web\backend;  mvn -B test
cd C:\Users\Yadesh\antigravity\CampusLostFound-Web\frontend; npm.cmd run build
cd C:\Users\Yadesh\antigravity\CampusLostFound-Web\frontend; npx.cmd playwright test --reporter=list
```

---

## G. Database Information (`CAMPUS_LF` on Oracle 11g XE `11.2.0.2.0`)

| Table | Primary Key | Sequence (`INC=1`, `NOCACHE`) | Foreign Keys | Key Constraints & Business Rules |
| :--- | :--- | :--- | :--- | :--- |
| `USERS` | `USER_ID` | `SEQ_USERS_ID` | — | `UQ_USERS_EMAIL`, `UQ_USERS_USERNAME`, `CK_USERS_ROLE` (`STUDENT`, `FACULTY`, `ADMIN`), `CK_USERS_YEAR` (null or 1–5), `CK_USERS_ACTIVE` (`0`/`1`). |
| `ITEMS` | `ITEM_ID` | `SEQ_ITEMS_ID` | — | `CK_ITEMS_STATUS` (`LOST`, `FOUND`, `CLAIMED`, `RETURNED`, `CLOSED`). Shared 1:1 with Lost/Found reports. |
| `LOST_REPORTS` | `LOST_ID` | `SEQ_LOST_REPORTS_ID` | `ITEM_ID → ITEMS`, `REPORTER_ID → USERS` | `UQ_LOST_ITEM_ID`, `CK_LOST_STATUS` (`ACTIVE`, `MATCHED`, `RESOLVED`, `CLOSED`). |
| `FOUND_REPORTS` | `FOUND_ID` | `SEQ_FOUND_REPORTS_ID` | `ITEM_ID → ITEMS`, `REPORTER_ID → USERS` | `UQ_FOUND_ITEM_ID`, `CK_FOUND_STATUS` (`ACTIVE`, `CLAIMED`, `CLOSED`). |
| `CLAIMS` | `CLAIM_ID` | `SEQ_CLAIMS_ID` | `FOUND_ID → FOUND_REPORTS`, `CLAIMANT_ID → USERS`, `LOST_ID → LOST_REPORTS` (nullable), `REVIEWED_BY → USERS` (nullable) | `CK_CLAIMS_STATUS` (`PENDING`, `APPROVED`, `REJECTED`). One approval auto-rejects competing `PENDING` claims. |
| `ITEM_MATCHES` | `MATCH_ID` | `SEQ_ITEM_MATCHES_ID` | `LOST_ID → LOST_REPORTS`, `FOUND_ID → FOUND_REPORTS` | `UQ_MATCH_PAIR (LOST_ID, FOUND_ID)`, `CK_MATCH_SCORE` (`0–100`), `CK_MATCH_STATUS` (`SUGGESTED`, `CONFIRMED`, `DISMISSED`). |

**Indexes:** `22` total (`6` PK unique + `5` UQ unique + `11` non-unique search/FK indexes).

**Verified Baseline (re-verified read-only on `2026-12-28` during pause):**
- `INSTANCE=xe | STATUS=OPEN | VERSION=11.2.0.2.0`
- `CAMPUS_LF`: `OPEN` (`LOCK=NONE`) | `SYSTEM`: `OPEN` (`LOCK=NONE`, password rotated on `2026-12-23`)
- `USERS=6` (`ADMIN:1`, `FACULTY:1`, `STUDENT:4`, all `ACTIVE=1`; IDs `1,5,6` BCrypt, IDs `2,3,4` non-BCrypt demo placeholders)
- `ITEMS=4` (`LOST:2`, `FOUND:2`)
- `LOST_REPORTS=2` (`ACTIVE:2`)
- `FOUND_REPORTS=2` (`ACTIVE:2`)
- `CLAIMS=1` (`CLAIM_ID=1`: `STATUS=PENDING`, `REVIEWED_BY=NULL`)
- `ITEM_MATCHES=2` (`MATCH_ID=1`: `SUGGESTED`, score `90`; `MATCH_ID=2`: `SUGGESTED`, score `80`)

---

## H. Testing and Verification History

### Historical Verified Results (Not Re-Executed During Pause)
- **Full Live Milestone 8 Phase D Run (`2026-12-23 20:57–20:58 +05:30`):**
  - Log: `C:\Users\Yadesh\.gemini\antigravity\brain\19853239-e6c0-4989-99cd-ac2970eba830\scratch\m8_phase_d_live_verify.log`
  - **Playwright full suite (8 suites, live Oracle + backend):** **`38 passed (41.6s)`**, `PLAYWRIGHT_ALL_EXIT_CODE=0`.
  - **Security & HTTP status matrix:** `401` unauth, `403` `STUDENT`/`FACULTY`, `405` `DELETE /api/admin/users/1`, `404` `PATCH /api/admin/users/1/role` & unmapped endpoint — all `PASS`.
  - **Live Admin Dashboard & User Management APIs:** baseline counts match, privacy checks pass, non-overlapping pagination, wildcard search, `400`/`404`/`409` self-deactivation — all `PASS`.
  - **Disposable user test (`pw_test_m8_20261223205718`):** Register `HTTP 201` (`userId=7`), active `/auth/me` `200`, deactivate `200`, existing JWT rejected `401`, new login rejected `403`, reactivate `200`, existing JWT restored `200`, cleaned up (`CLEANUP_DELETED_USERS=1`, baseline preserved).
  - **Result:** **`M8_PHASE_D_RESULT=PASS`**.
- **Isolated Read-Only Audit Verification (`2026-12-28 17:32–17:33 +05:30`):**
  - **Maven (`mvn -B test`, isolated temp copy):** **`104/104` passed**, `0` failures, `0` errors, `0` skipped, `BUILD SUCCESS` (`20.330 s`).
  - **Frontend Vite build (isolated temp outDir):** `126` modules built cleanly (`1.30 s`, exit `0`).
  - **Mocked Playwright UI (isolated outputs, route-mocked):** **`21/21` passed** (`admin-dashboard`: 5, `claims`: 8, `search-matching`: 8). *Mocked tests verify UI behavior, not live DB persistence.*
  - **Live Playwright (17 tests):** `auth`, `found-reports`, `image-upload`, `lost-reports`, `role-permissions` were skipped on `2026-12-28` because `:8081`/`:5173` were stopped and live credentials were not entered.

### Previously Resolved Issues
1. **M8 Phase D disposable registration `HTTP 400`:** Test script sent `fullName = "PW Test M8 User"` (contained digit `8`, violating `RegisterRequest`'s `^[A-Za-z .'-]+$`). Fixed in `run_m8_phase_d_live_verify.ps1` only (`"PW Test User"`); no app bug existed.
2. **Legacy hardcoded DB credential:** Removed from `src/com/lostfound/util/DBUtil.java` and recompiled `bin/com/lostfound/util/DBUtil.class` (commit `2337957`), added `bin/` and `*.class` to `.gitignore`, and Oracle `SYSTEM` password was rotated locally (`STATUS=OPEN`).
3. **M8 Phase B.1 `500` on unmapped routes:** Added `NoResourceFoundException` (`404`) and `HttpRequestMethodNotSupportedException` (`405`) handlers to `GlobalExceptionHandler.java`.
4. **M7 Phase A concurrency audit:** Fixed stale Hibernate L1 cache and lost-report race with scalar ID pre-fetch + deterministic `FOUND_REPORTS → LOST_REPORTS` pessimistic row locks.
5. **M6 Phase D test cleanup & strict-mode locators:** Hardened `finally` cleanup waits and scoped Playwright headings to `level: 1` / `.detail-info .info-box`.

### Verification Scripts Available (External Scratch Directory)
Location: `C:\Users\Yadesh\.gemini\antigravity\brain\19853239-e6c0-4989-99cd-ac2970eba830\scratch\`
- `run_m8_phase_d_live_verify.ps1` (latest full live verification script — M8 + all 38 Playwright tests + disposable-user lifecycle)
- `run_m7_phase_d_live_verify.ps1` (M7 claim API & concurrency live script)
- `run_phase_d_live_verify.ps1` (M6 search & matching live script)
- `run_playwright_full.ps1`, `restart_backend_verified.ps1`, `setup_and_verify_admin.ps1`, `reset_and_verify_campus_lf.ps1`, `run_milestone3.ps1`, `run_milestone3_finish.ps1`
- Corresponding sanitized `.log` reports (`m8_phase_d_live_verify.log`, `m7_phase_d_live_verify.log`, `phase_d_live_verify.log`, `playwright_full_run.log`, etc.).

### Checks Executed During This Pause Operation (`2026-12-28`)
- Read-only Git inspection (branch, hash, status, remote, `ls-remote`, Eclipse repo) — **Verified**.
- Process & port inspection (`Get-CimInstance Win32_Process`, `Get-NetTCPConnection`) — **Verified** (`0` Java/Node dev processes running; only Oracle on `1521`/`8080`).
- Read-only Oracle baseline SELECT check — **Verified** (`USERS=6`, `ITEMS=4`, `LOST_REPORTS=2`, `FOUND_REPORTS=2`, `CLAIMS=1`, `ITEM_MATCHES=2`, sample statuses unchanged).
- Tests/builds were **not** re-run during pause (already verified identically on unmodified `2337957` earlier the same day).

### Known Testing Limitations
- No automated `@DataJpaTest` / Testcontainers DB integration tests in Maven (`mvn test` uses mocks/`@WebMvcTest`).
- 21 of 38 Playwright tests use mocked API routes; 17 require live `:8081` + Oracle + interactive credentials.

---

## I. GitHub Information

- **Repository URL:** `https://github.com/yadesh-coder/CampusLostFound` (public)
- **Active Branch:** `web-app`
- **Current Commit Hash (`HEAD` & `origin/web-app`):** `233795726be04871de0b879a4892755d87af451f`
  - `2337957` — `security: remove hardcoded legacy database credentials`
  - `8d56578` — `feat: update CampusLostFound web application`
- **Remote Sync Status (before creating this file):** `0` ahead, `0` behind (completely synchronized).
- **Protected `main` Branch:** `4f556f41c1d5b5d2bbc896578287f280b381ddbc` (`protected: true`, force pushes blocked, deletions restricted, PR/status checks not yet required).
- **Original Eclipse Repository:** `C:\Users\Yadesh\eclipse-workspace\CampusLostFound` — clean, `HEAD` `244c959a426ced79ac294d9757c1afbcc6f1c68e`.
- **Uncommitted Changes After Pause:** Only this newly created untracked file: `PROJECT_CONTINUATION.md`. *(Do not commit/push without explicit approval.)*
- **Historical Credential Note:** Although `HEAD` on `web-app` is clean, the old legacy `SYSTEM` password remains in historical commits `244c959..8d56578` on public `origin/main` and `origin/web-app`. The password has already been rotated on the local Oracle instance (`STATUS=OPEN`).

---

## J. Pending Development Work (NOT Yet Implemented)

### Phase 1 — Documentation and Security Hardening
1. Rewrite `README.md` with full architecture, features, stack, setup steps, env vars, API overview, testing instructions, and screenshots.
2. Update `PLAYWRIGHT_TEST_REPORT.md` to reflect Milestone 8 (`38/38` live pass + `M8_PHASE_D_RESULT=PASS`).
3. Sanitize `backend/src/main/java/com/campus/lostfound/controller/DbHealthController.java` (restrict to `ADMIN` or stop exposing `connectedUser`, `tableCounts`, and raw `ex.getMessage()` publicly).
4. Review and remove duplicate `backend/src/main/java/com/campus/lostfound/config/CorsConfig.java` (let `SecurityConfig.corsConfigurationSource()` be the single source of truth).
5. Confirm historical credential remediation decision (Oracle `SYSTEM` password already rotated; decide whether to leave history as-is or rewrite history later with `git filter-repo` before merging `web-app` into `main`).

### Phase 2 — Functional & UI Improvements
1. Implement `color` filter across `SearchController`, `SearchService`, `SearchQueryRepository`, `searchApi.js`, and `SearchPage.jsx`.
2. Improve `ADMIN` navigation in `Navbar.jsx` (group admin links into a clean dropdown to avoid crowding on 1280px–1366px screens).
3. Review unused helpers in `frontend/src/services/claimApi.js` (`getClaimById`, `listClaimsForFoundReport`) — wire into UI or remove.
4. Polish responsive layout and minor accessibility checks across smaller laptop/mobile viewports.
5. Review remaining minor cleanup (`AdminAreaPage.jsx` overlap with `AdminDashboardPage.jsx`, 3 non-BCrypt placeholder demo hashes in `sample_data.sql` documentation/handling, `localhost:8081` env fallback comments).

### Phase 3 — Deployment Preparation
1. Create multi-stage `backend/Dockerfile` (and optional `docker-compose.yml`).
2. Add GitHub Actions CI workflow (`.github/workflows/ci.yml`: `mvn -B test` + `npm run build`).
3. Add production Spring configuration (`application-prod.properties`) and environment variable checklist.
4. Cloud database planning (Oracle Cloud Always Free Autonomous DB wallet JDBC **or** separate `postgres` profile for free PaaS demo while keeping Oracle locally).
5. Replace ephemeral local-disk `uploads/` with an optional persistent object-storage adapter (Cloudinary / S3 / Supabase Storage).
6. Write deployment guide (`docs/DEPLOYMENT.md`).
7. Optional: Add Swagger / OpenAPI (`springdoc-openapi`) documentation for interactive API exploration in interviews.

---

## K. Future Development Roadmap

| Order | Phase / Task | Priority | Key Affected Files | Dependencies | Est. Effort | Acceptance Criteria & Verification |
| :---: | :--- | :---: | :--- | :--- | :---: | :--- |
| 1 | Rewrite `README.md` & update `PLAYWRIGHT_TEST_REPORT.md` | P1 | `README.md`, `PLAYWRIGHT_TEST_REPORT.md` | None | 1 hr | Accurate M1–M8 docs, setup steps, zero secrets |
| 2 | Sanitize `DbHealthController.java` & remove duplicate `CorsConfig.java` | P2 | `DbHealthController.java`, `SecurityConfig.java`, `CorsConfig.java`, `DbHealthControllerTest.java` | None | 45 min | Public health leaks removed; `mvn -B test` passes |
| 3 | Confirm historical credential policy & PR review readiness | P2 | GitHub branch/history (approval required) | Phase 1 tasks | 30 min | Explicit decision recorded; `main` stays protected |
| 4 | Implement `color` filter in Search | P2 | `SearchController`, `SearchService`, `SearchQueryRepository`, `SearchPage.jsx`, tests | None | 1.5–2 hrs | `GET /api/search?color=...` works + unit & PW tests pass |
| 5 | Admin `Navbar` grouping + unused `claimApi` cleanup + responsive polish | P3 | `Navbar.jsx`, `claimApi.js`, `App.css` | None | 1.5 hrs | Clean nav at 1280px & mobile; `38/38` PW pass |
| 6 | Backend `Dockerfile` + GitHub Actions CI + `application-prod.properties` | P1 (deploy) | `backend/Dockerfile`, `.github/workflows/ci.yml`, `application-prod.properties` | Phase 1 | 2–3 hrs | Container builds cleanly; CI green on `web-app` |
| 7 | Cloud DB + persistent image storage + `docs/DEPLOYMENT.md` (+ optional OpenAPI) | P1 (deploy) | `FileStorageService`, `pom.xml`, `docs/DEPLOYMENT.md` | Task 6 | 3–5 hrs | Live demo URL works end-to-end with persistent uploads |

---

## L. Project Restart Instructions

When returning to this project later:

1. **Verify Git state (stay on `web-app`):**
   ```powershell
   cd C:\Users\Yadesh\antigravity\CampusLostFound-Web
   git status -sb
   git branch -vv
   git fetch origin
   ```
2. **Verify toolchain versions:**
   ```powershell
   $env:JAVA_HOME = [Environment]::GetEnvironmentVariable('JAVA_HOME','Machine')
   $env:Path = [Environment]::GetEnvironmentVariable('Path','Machine') + ';' + [Environment]::GetEnvironmentVariable('Path','User')
   java -version; mvn -v; node -v; npm.cmd -v
   ```
3. **Check for port conflicts (especially Smart Attendance on port `8081`!):**
   ```powershell
   Get-NetTCPConnection -State Listen -LocalPort 8081,5173,1521 -ErrorAction SilentlyContinue | Select-Object LocalPort, OwningProcess
   Get-CimInstance Win32_Process | Where-Object { $_.Name -match '^(java|node)\.exe$' } | Select-Object ProcessId, Name, CommandLine
   ```
   *(If Smart Attendance is running on `8081`, either stop it cleanly from its own workspace or start this backend with `$env:SERVER_PORT = "8082"` and update `VITE_API_BASE_URL` temporarily.)*
4. **Verify Oracle XE connectivity (read-only):**
   ```powershell
   Get-Service OracleServiceXE, OracleXETNSListener
   "SELECT USER, 'OK' FROM DUAL; EXIT;" | sqlplus -S / as sysdba
   ```
5. **Start Backend** (using private env vars as shown in Section F — never hardcode passwords) and confirm `GET http://localhost:8081/api/health` returns `200 UP`.
6. **Start Frontend** (`npm.cmd run dev` in `frontend/`) and open `http://localhost:5173`.
7. **Run baseline checks** before editing:
   - `mvn -B test` (expect `104/104`)
   - `npm.cmd run build` (expect exit `0`)
   - Optionally run `run_m8_phase_d_live_verify.ps1` for full live Oracle + Playwright verification.
8. **First task to start:** **Phase 1 — Rewrite `README.md`, update `PLAYWRIGHT_TEST_REPORT.md`, sanitize `DbHealthController.java`, and remove duplicate `CorsConfig.java`.**

---

## M. Ready-to-Paste Future Antigravity Prompt

```text
Resume development of my Campus Lost & Found Web project.

Project root: C:\Users\Yadesh\antigravity\CampusLostFound-Web
Protected original Eclipse repo (DO NOT MODIFY): C:\Users\Yadesh\eclipse-workspace\CampusLostFound
GitHub repository: https://github.com/yadesh-coder/CampusLostFound
Active branch: web-app (DO NOT modify or force-push main)

First, read PROJECT_CONTINUATION.md completely to restore context.
Then perform a quick read-only check of:
1. git status -sb, current branch, HEAD commit, and origin/web-app sync.
2. Whether ports 8081, 5173, and 1521 are in use (note: my Smart Attendance project also uses port 8081 — NEVER stop unrelated processes).
3. Oracle XE service status and CAMPUS_LF baseline row counts (SELECT only).
4. Do NOT expose passwords, JWT secrets, or tokens. Do NOT modify database schema or sample data. Do NOT push to GitHub without my approval.

Report the current state briefly, then propose the implementation plan for Phase 1 from PROJECT_CONTINUATION.md (rewrite README.md, update PLAYWRIGHT_TEST_REPORT.md, sanitize DbHealthController.java, remove duplicate CorsConfig.java) and wait for my approval before editing any files.
```
