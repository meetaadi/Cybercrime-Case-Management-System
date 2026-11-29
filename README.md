# Cleartrail

Cleartrail is a cybercrime case-management application built with HTML, CSS, and JavaScript; Java 17, Jakarta Servlets, and JDBC; and MySQL 8. It includes authenticated complainant, investigator, forensic analyst, and administrator workspaces.

> **Development and training project.** Do not enter real case information or deploy this application for operational casework. Protected evidence-file storage, chain-of-custody actions, and analysis approval are not implemented.

## What works

- Complainants can register, sign in, submit reports, and view their complaints.
- Staff sign in through authenticated sessions. Staff accounts are provisioned by administrators or by the bootstrap script, and temporary passwords must be changed at first sign-in.
- Administrators can view current cases, provision staff, assign or reassign investigators and forensic analysts, and change case status.
- Assigned investigators can view their cases, add attributed case notes, and register evidence metadata.
- Assigned forensic analysts can view examinations, register evidence metadata, and create analysis records with separate observations, interpretations, conclusions/limitations, tool names, versions, and draft or pending-review status.
- Workflow records are stored through the Java API in MySQL. The API enforces sign-in, role permissions, case assignments, and CSRF checks for authenticated write operations.

Evidence registration stores metadata and an optional SHA-256 value supplied by the user. It does **not** upload or verify a photo or other evidence file. Analysis submission does not complete a review or approval.

## Technology and requirements

Install these before running the application:

- JDK 17 or newer
- Apache Maven 3.9 or newer
- MySQL 8.0.16 or newer
- Apache Tomcat 10.1 (Servlet 6 / Jakarta compatible)

Maven downloads the project dependencies from `pom.xml` during the build. They include Jakarta Servlet API 6.0, MySQL Connector/J 9.2, and Jackson Databind 2.18.2. The servlet API is supplied by Tomcat.

## Get the source

Clone the repository, then open a terminal in the folder containing `pom.xml`:

```bash
git clone https://github.com/meetaadi/Cybercrime-Case-Management-System.git
cd Cybercrime-Case-Management-System
```

In Eclipse, import this folder as an existing Maven project. You can run the build from Eclipse's Maven tools or from the terminal commands below.

## Set up a new MySQL database

These steps are for a **new, empty database**:

1. Create a database in MySQL Workbench or run:

   ```sql
   CREATE DATABASE cybercrime_case_management
     CHARACTER SET utf8mb4
     COLLATE utf8mb4_0900_ai_ci;
   ```

2. Select `cybercrime_case_management` as the default schema in Workbench.
3. Open and execute `database/migrations/V1__case_and_evidence_foundation.sql` against that schema. V1 creates the initial users, cases, assignments, notes, evidence metadata, and audit tables. It does not add synthetic case data.
4. In the project root, create `local-db.properties` with your own local MySQL values:

   ```properties
   DB_URL=jdbc:mysql://localhost:3306/cybercrime_case_management
   DB_USERNAME=your_local_mysql_user
   DB_PASSWORD=your_local_mysql_password
   ```

   Change the database name or connection details if yours differ. Keep this file private; it is ignored by Git. Environment variables named `DB_URL`, `DB_USERNAME`, and `DB_PASSWORD` override values in the file.

**Already have a database with V1 applied?** Do not run V1 a second time. The provisioning command below adds missing V2/V3 login and staff fields and the V4 forensic-analysis table, then inserts only staff identities that are missing.

## Build the WAR

From the project root:

```sh
mvn clean package
```

The deployable file is:

```text
target/case-management-system.war
```

If PowerShell says `mvn` is not recognized, install Maven and add its `bin` directory to PATH, or build from Eclipse's Maven integration.

## Provision the initial staff accounts

Run this once from the project root in PowerShell, after MySQL is running and the database settings are configured:

```powershell
.\scripts\provision-staff.ps1
```

The script applies missing V2, V3, and V4 schema changes and creates the sample staff accounts without inserting cases. It is safe to rerun: existing staff email addresses are left unchanged.

The initial accounts use the one-time password `Casework#2026` and must change it immediately at first sign-in. These are public training credentials; never use them for real accounts or a live system.

### Initial staff accounts

| Role | Login emails |
| --- | --- |
| Investigators, Team 1 | `avery.morgan@team1.casework.local`, `casey.brooks@team1.casework.local` |
| Forensic analyst, Team 1 | `riley.chen@team1.casework.local` |
| Investigators, Team 2 | `devon.price@team2.casework.local`, `reese.bennett@team2.casework.local` |
| Forensic analyst, Team 2 | `jules.park@team2.casework.local` |
| Investigators, Team 3 | `kai.thompson@team3.casework.local`, `sage.wilson@team3.casework.local` |
| Forensic analyst, Team 3 | `noor.ali@team3.casework.local` |
| Investigators, Team 4 | `emery.clark@team4.casework.local`, `finley.gray@team4.casework.local` |
| Forensic analyst, Team 4 | `dakota.ross@team4.casework.local` |
| Administrators | `morgan.ellis@admin.casework.local`, `harper.lee@admin.casework.local`, `cameron.reed@admin.casework.local`, `blake.patel@admin.casework.local` |

Complainants create their own accounts from the sign-in page. Staff cannot self-register with elevated roles.

## Deploy to Tomcat on Windows

1. Make sure the database settings are available to Tomcat. The app reads `local-db.properties` from its working directory, or from the path in the JVM property `-Ddb.config.path`. It can also read the three `DB_*` environment variables. One Windows option is to create `bin\setenv.bat` in your Tomcat installation with:

   ```bat
   set "DB_URL=jdbc:mysql://localhost:3306/cybercrime_case_management"
   set "DB_USERNAME=your_local_mysql_user"
   set "DB_PASSWORD=your_local_mysql_password"
   ```

   Replace the sample values and keep `setenv.bat` outside the Git repository. Tomcat loads it when it starts.
2. Copy `target\case-management-system.war` into Tomcat's `webapps` folder.
3. Start Tomcat by running `bin\startup.bat` from the Tomcat installation folder.
4. Open [http://localhost:8080/case-management-system/](http://localhost:8080/case-management-system/).
5. Confirm the app can reach MySQL at [http://localhost:8080/case-management-system/api/health/database](http://localhost:8080/case-management-system/api/health/database). A healthy response is `{"database":"connected"}`.
6. To stop Tomcat, run `bin\shutdown.bat`.

Alternatively, configure Tomcat's JVM with `-Ddb.config.path=C:/absolute/path/to/local-db.properties`. Do not put credentials in frontend files or commit them to Git.

Tomcat redeploys a WAR when it is copied into `webapps`. Rebuild with Maven only after changing application code; a README-only change does not require a rebuild.

## First-use walkthrough

1. Sign in as an administrator with one of the initial staff emails and the one-time password above. Change the password when prompted.
2. Register a complainant account and submit a test report.
3. Return to the administrator workspace and assign that case to an investigator and a forensic analyst.
4. Sign in as the assigned investigator to add notes and evidence metadata.
5. Sign in as the assigned forensic analyst to register evidence metadata and save an analysis draft or submit it as pending review.

The sample staff provisioning does not create cases or assign them. Staff case queues remain empty until a complainant submits a case and an administrator assigns it.

## API overview

The browser app and Java API are served from the same Tomcat context.

| Endpoint | Purpose |
| --- | --- |
| `POST /api/auth/register` | Create a complainant account |
| `POST /api/auth/login`, `GET /api/auth/me`, `POST /api/auth/logout` | Sign in, restore session, and sign out |
| `PUT /api/auth/password` | Change the signed-in user's password |
| `GET /api/cases`, `POST /api/cases` | View permitted cases or submit a complainant report |
| `GET/POST /api/cases/{reference}/notes` | Read or add notes for an assigned case |
| `GET/POST /api/cases/{reference}/evidence` | Read or register evidence metadata for an assigned case |
| `GET/POST /api/cases/{reference}/analysis` | Read or create forensic analysis records; forensic analysts only |
| `GET/POST /api/admin/staff` | List or provision staff; administrators only |
| `GET /api/admin/cases` | List cases with assignment details; administrators only |
| `PUT /api/admin/cases/{reference}/assignments` | Assign or reassign staff; administrators only |
| `PATCH /api/admin/cases/{reference}/status` | Change case status; administrators only |
| `GET /api/health/database` | Read-only database connectivity check |

Authenticated write operations require a signed-in session and a CSRF token. Public account registration and sign-in start a session; the frontend handles the token for later requests.

## Repository layout

```text
frontend/                   HTML, CSS, JavaScript, and visual assets
backend/src/main/java/      Servlet controllers, services, repositories, models
backend/src/main/resources/ Backend resources
database/migrations/        Versioned MySQL schema
scripts/                    Local staff provisioning script
pom.xml                     Maven WAR build and dependencies
```

The companion `AGENT.md` describes the development roadmap. `PALETTE.md` documents the visual palette experiment. Publish both files at the repository root if you want these links and references to resolve.

## Security and project limits

This is a local development/training project, not an agency-approved or production-ready case-management system. It does not upload or securely store photos or other evidence files, verify a supplied hash against a file, implement evidence custody transfers, perform review approvals, send reports to external authorities, or make legal determinations. Do not use real personal, complainant, or case data.

The sample staff password is deliberately public and must never be reused outside this training database. For any deployment beyond local demonstration, replace the sample credentials, configure HTTPS and secure cookies, review access controls and logging, and obtain appropriate security, legal, privacy, and operational review.


