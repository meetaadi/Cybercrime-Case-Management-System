# Cleartrail — Cybercrime Case Management

A Cybercrime Case Management System using HTML, CSS, and JavaScript on the frontend; Java with object-oriented design, Jakarta Servlets, and JDBC on the backend; and MySQL for persistence.

## Platform overview

Cleartrail's sign-in, complainant registration, session restoration, sign-out, case listing, complaint submission, staff provisioning, admin case assignment, case status updates, case notes, evidence metadata, and forensic analysis drafts use the Java API and MySQL. Staff must replace their temporary password before using role-protected workspace operations. Protected binary evidence storage, chain-of-custody events, and review/approval workflows remain future work.

## Prerequisites

- JDK 17 or newer
- Apache Maven 3.9 or newer
- A Jakarta Servlet 6.0 compatible application server for deployment (for example, Tomcat 10.1)
- MySQL 8.0.16 or newer

## Build

From the project root, package the WAR with:

```sh
mvn clean package
```

The output will be `target/case-management-system.war`. Deploy the WAR to a Jakarta Servlet-compatible container and open the deployed application URL. The frontend calls the API on the same origin; serving `frontend/` by itself will not connect to Java. The Servlet container must be able to access the MySQL configuration at runtime.

## Account access

Complainants can register from the sign-in screen. Staff accounts are provisioned by an administrator in **Staff accounts**, or from the one-time provisioning command below. The command restores the previous 16 simulated staff identities. It inserts only missing email addresses, hashes the shared temporary password `Casework#2026`, and requires each provisioned staff member to change that password at first sign-in.

## Database configuration

The V1 schema must already be present in your local MySQL server. Do not apply V1 again. The staff provisioning command checks for the V2 credential fields, V3 team/password-rotation fields, and V4 forensic-analysis table, adding missing items without changing existing case records.

Edit `local-db.properties` in the project root with your local MySQL username and password. It is excluded from Git. For a local database named `cybercrime_case_management`, its contents are:

```text
DB_URL=jdbc:mysql://localhost:3306/cybercrime_case_management
DB_USERNAME=your_local_mysql_user
DB_PASSWORD=your_local_mysql_password
```

If you used another schema name, replace `cybercrime_case_management` in `DB_URL` with that name. Environment variables with the same names override values in this local file. If the application server runs with a different working directory, set the JVM property `-Ddb.config.path=C:/absolute/path/to/local-db.properties`.

## Project layout

```text
frontend/                       # HTML, CSS, browser JavaScript, images
backend/src/main/java/          # Java application code
backend/src/main/resources/     # Backend resources
database/migrations/            # Versioned MySQL schema migrations
pom.xml                         # Maven WAR configuration and dependencies
```

The roadmap in `AGENT.md` is authoritative for future work. Keep credentials out of source control and use environment or deployment configuration for secrets when database integration is implemented.

## Palette experiment

The current full palette experiment uses charcoal, electric cyan (`#38BDF8`), muted gold (`#D4A84F`), cool violet (`#A78BFA`), coral (`#FB7185`), and icy blue (`#BFDBFE`) in both light and dark themes. Previous green-free styles and rollback steps are documented in [PALETTE-EXPERIMENT.md](PALETTE-EXPERIMENT.md).

## Workflows not yet connected

Investigators and forensic analysts can register evidence metadata, add attributed case notes, and view records on cases currently assigned to them. Forensic analysts can append analysis records with separate observations, interpretations, conclusions/limitations, tool and version, and draft or pending-review status. Binary file uploads, protected evidence storage, chain-of-custody events, and the actual review/approval actions are not connected yet. See `AGENT.md` for the remaining roadmap.

## Java API foundation

- `POST /api/auth/register` creates a complainant account. Passwords must be 12–128 characters and are stored as PBKDF2-HMAC-SHA256 hashes with a per-user random salt.
- `POST /api/auth/login`, `GET /api/auth/me`, and `POST /api/auth/logout` manage an HTTP session and CSRF token.
- `GET /api/cases` returns cases visible to the signed-in role. `POST /api/cases` accepts complainant case submissions.
- `GET` and `POST /api/cases/{reference}/notes` and `/evidence` are available to assigned investigators and forensic analysts.
- `GET` and `POST /api/cases/{reference}/analysis` are available to assigned forensic analysts only. A POST appends a draft or pending-review analysis record; it does not approve the record.
- `GET /api/health/database` performs a read-only `SELECT 1` connection check.

Sign-in and registration accept JSON. After sign-in, the response includes a CSRF token; send it in the `X-CSRF-Token` header on state-changing requests. The API session uses an HTTP-only cookie.

The connected frontend uses these endpoints for authentication, case intake, staff records, assignments, notes, evidence metadata, and forensic analysis. Staff provisioning and assignment endpoints require an administrator session and CSRF token. Set `COOKIE_SECURE=true` when deploying behind HTTPS. Binary evidence uploads and analysis approvals remain unimplemented; treat this as an in-progress platform, not a production-ready case system.

## Restore the staff accounts

After building the WAR and configuring `local-db.properties`, run this once from the project root:

```powershell
.\scripts\provision-staff.ps1
```

The command applies missing V2/V3/V4 schema and inserts the 16 staff accounts without changing existing case records. The shared password `Casework#2026` is temporary; every restored account must change it at first sign-in. Administrators can provision additional staff from the **Staff accounts** page.
