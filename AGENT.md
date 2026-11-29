# Development Roadmap and Agent Instructions

## Project goal

Build a Cybercrime Case Management System using HTML, CSS, and JavaScript; Java with object-oriented design, Jakarta Servlets, and JDBC; and MySQL.

## Phase execution rule

Implement only the phase the user explicitly authorizes. The Java API is connected to frontend authentication, complainant intake, staff login, role-scoped case views, administrator staff provisioning, case assignment/reassignment, status updates, assigned-staff notes, evidence metadata, forensic analysis drafts, and audit entries. V2 credentials, V3 staff metadata, and V4 forensic-analysis schema migrations are supported by the staff bootstrap command. Sixteen prior synthetic staff identities were inserted into MySQL with hashed temporary passwords and mandatory first-login rotation. Protected binary evidence storage, custody workflows, analysis review approvals, reports, and production event delivery remain incomplete. Do not use real case data until security and operational controls are reviewed. Do not implement additional work outside the user's instruction. Do not modify unrelated projects.

## Completed project foundation

- Maven WAR project, Java 17 compiler target, Jakarta Servlet API, MySQL JDBC driver.
- Frontend, backend, and database directories at the project root; Maven maps the frontend into the WAR and compiles backend Java sources.
- `README.md` and this roadmap.

This foundation does not include application features or a running system.

## Numbered workflow phases

### Phase 1 — Login and authentication (simulated frontend implemented; production deferred)

- Implement account sign-in and sign-out, session lifecycle, password reset/recovery workflow, and safe account status handling.
- Store passwords using a modern adaptive password hash; never store or log plaintext passwords or recovery secrets.
- Enforce authorization on the server for every protected route and operation; hiding a page or control in the browser is not authorization.
- Establish role and permission definitions for complainants, investigators, forensic analysts, administrators, and any approved additional roles. Apply least privilege and deny access by default.
- Protect sessions and forms against session fixation, CSRF, brute force, credential enumeration, unsafe redirects, and common injection risks.
- Record security-relevant events with timestamps and actor identifiers while excluding credentials and unnecessary sensitive content.
- Define safe account registration and verification rules before allowing public registration. Do not allow a registrant to grant themselves investigator, forensic, or administrator privileges.
- Simulator implementation: user selection and a password form gate all dashboards; seeded account passwords are stored as per-user salted SHA-256 hashes in browser `localStorage`; new registrations create complainant accounts only. This is for demo flow only. The client-side hash can be inspected/modified and is not acceptable production password storage or access control.
- Java API implementation: PBKDF2-HMAC-SHA256 credentials, HTTP session authentication, CSRF-protected state changes, complainant-only public registration, role-scoped case reads, case intake, login throttling, assigned investigator/forensic note and evidence-metadata workflows, forensic analysis drafts/submissions, and a read-only database health endpoint. The frontend uses these endpoints. Staff accounts require administrator provisioning or the one-time `ProvisionLegacyStaff` command. Temporary staff passwords must be rotated before casework endpoints are available. V2/V3/V4 add credentials, team identifiers, password rotation, and analysis records while preserving V1 case records.

### Phase 2 — Simulated users and role-based dashboard (implemented prototype)

- Build a clearly labeled simulated environment with synthetic users, cases, evidence, lawyer/contact details, and activity. Never seed it with real personal or case data. Keep simulation data isolated from any future production environment.
- Provide representative seeded accounts for each role and enforce role-specific navigation and server-side access.
- **Complainant/new user experience:** home, new complaint intake, previous complaints, and profile. Include a case-type dropdown with at least these ten categories: online scam/fraud; identity theft/account takeover; phishing; cyberstalking/threats; harassment and bullying; intimate-image abuse/sextortion; impersonation; unauthorized access/hacking; data/privacy breach; and other cybercrime. Allow a safe description and attachment flow, explain that intake does not itself establish an offence or guarantee a response, and support acknowledgement/reference number and status tracking.
- **Investigator experience:** home, assigned cases, case details, evidence and records (images, videos, chats, documents, URLs, and other permitted formats), notes, tasks/follow-ups, activity history, and profile. Keep original evidence separate from annotations and working copies.
- **Forensic analyst experience:** home, assigned examinations, evidence register, chain-of-custody events, current analysis/examination workspace, methods and tool/version records, findings, report drafts, review/approval status, and profile. Analysis pages must distinguish observations, interpretations, and conclusions.
- **Administrator experience:** home and current-cases/operations view showing assignment and status, workload, and which authorized investigators and forensic staff are assigned or working. Include complaint triage and assignment to the relevant authority/team, and display complainant/respondent counsel names and contact details only when supplied, necessary, authorized, and protected by role-based access. Do not imply that administrators can access evidence contents or edit forensic findings by virtue of the role alone.
- Add role-appropriate notifications, queues, clear empty/error states, accessible responsive pages, and audit history for sensitive actions. Define permitted visibility of complainant, subject/respondent, and lawyer contact data.
- Treat category selection and simulated dashboard status as workflow aids, not legal conclusions or official agency referrals.
- Current implementation is in `frontend/index.html`, `frontend/assets/css/`, and `frontend/assets/js/app.js`. It is a browser-only prototype: no servlet endpoints, MySQL persistence, server-side upload handling, notification service, identity verification, or server-side authorization are implemented. Form submissions, photos, and assignment/note interactions are browser-local prototype behavior.
- Role switching is solely for previewing role-specific pages. It must not be represented as secure access control. Complete Phase 1 before using any non-simulated or sensitive data.

### Phase 3 — Real case solution and evidence lifecycle (in progress)

- Replace simulation-only workflows with controlled persistence and operational case lifecycle: submission, triage, conflict/safety checks, assignment, investigation, examination, supervisory/legal review where required, disposition, retention, and closure/reopening.
- Design evidence records by media/source type, including original source, acquisition method and authority/consent basis as applicable, collector, date/time and time zone, device/account/source identifiers, metadata, hash algorithm/value, storage location, access history, transfers, and derived working copies.
- Preserve originals as read-only where technically possible; verify cryptographic hashes on intake and after transfer; document every access, transfer, export, transformation, and analysis action. Maintain append-only, attributable chain-of-custody and audit records with controlled corrections rather than silent edits.
- Store files in protected storage outside public web roots. Apply encryption in transit and at rest, least-privilege access, malware scanning/quarantine, file size/type limits, backup and recovery controls, and documented retention/legal-hold/disposal procedures.
- Support evidence types such as screenshots, images, video, chat/message exports, email, logs, URLs/web content, documents, and device/cloud exports, while recording format limitations and provenance. Do not imply that a screenshot alone establishes authenticity.
- Record investigation notes, hypotheses, actions, requests, interview/contact records where authorized, tasks, decisions, and supervisory review with author and timestamps. Preserve source records and distinguish facts, allegations, analytical interpretation, and findings.
- Provide controlled case assignment and reassignment, separation of duties, supervisory review, conflict-of-interest handling, and approval gates for evidence export, external disclosure, case disposition, and other high-impact actions.
- Support legal mapping as a reference workflow: record alleged conduct, relevant jurisdiction, candidate statute/section and version/date, elements requiring proof, supporting and contradicting evidence, reviewer, and rationale. A qualified authorized human must validate legal applicability. Never automatically declare a person guilty, infer a law was broken from category alone, or present a calculation as a legal determination.
- Where calculations are required (for example, loss totals, event timelines, or integrity checks), define inputs, units, provenance, formula/version, uncertainty, rounding, and reviewer approval; preserve reproducible calculation records. Do not calculate legal damages, liability, or sentencing without a defined jurisdiction-specific, reviewed rule.
- Keep complainant and respondent roles neutral and separate from findings of guilt. Record lawyers and contact information only when provided and appropriate, with provenance, purpose, consent/legal basis as required, and field-level access controls.
- Map operational procedures to the applicable jurisdiction, agency policy, privacy/data-protection rules, evidence rules, records schedule, and legal authority before live use. This roadmap is not legal advice or an agency-approved SOP.
- Initial implementation: `database/migrations/V1__case_and_evidence_foundation.sql` defines users, cases, assignments, encrypted participant/counsel contact fields, evidence metadata, custody events, notes, legal-mapping reviews, and audit events. The user has copied and applied this schema manually to a local MySQL database; do not instruct them to reapply it to that initialized database. The SQL file remains the versioned schema reference. `DatabaseConnectionFactory` reads DB credentials from local properties or environment settings; `CaseRecord`, `CaseStatus`, and `CaseRepository` provide initial domain/JDBC primitives.
- Current operational endpoints include administrator-only staff listing/provisioning, role-validated investigator/forensic assignments and reassignment, case status updates, assigned-staff notes, evidence metadata registration, forensic analysis draft/submission records, and audit events for sensitive writes. The provisioning command idempotently adds missing schema and inserts the previous 16 synthetic staff records without changing case records. Protected file uploads, custody transfers/access events, append-only analysis review/approval, immutable audit enforcement, and legal/report approval workflows are still missing. This remains an in-progress platform and must not be used for real case evidence until controls are implemented and reviewed.

### Phase 4 — Simulated dataset and real-time operation (in progress)

- Expand synthetic scenarios to exercise all roles, categories, assignment paths, evidence formats, approvals, exceptions, and lifecycle states. Clearly label all generated people, records, evidence, and dashboards as simulated.
- Implement operational real-time updates for assigned work, case status, evidence custody events, review/approval queues, and notifications, with authorization rechecked on every subscription and event.
- Use reliable event delivery, idempotent updates, ordering/timestamps, reconnect behavior, access-scoped subscriptions, and audit logs; prevent one user's role or case access from leaking through live updates to another.
- Define production configuration separately from simulation, with migration/backup/restore procedures, monitoring, incident response, secrets management, and deployment/rollback documentation.
- Validate under concurrent users, duplicate/retried events, failure/recovery, permission changes, and high-volume evidence metadata. Conduct security, privacy, accessibility, usability, and operational review before any real case data is enabled.
- Require organizational authorization, trained users, approved procedures, and a documented readiness review before production use. Real-time software features do not replace official reporting channels, emergency response, investigator judgment, or agency SOPs.
- Current implementation expands the synthetic browser dataset to cover all ten complaint categories and adds an opt-in live activity simulator to each role's home page. It advances synthetic case statuses and appends timestamped sample events in the open browser session. It does not use WebSocket/SSE, a server event bus, the database, cross-user delivery, persistent data, or real notifications.
- The remainder of Phase 4, including real server-side event delivery with authenticated, per-case authorization and failure/reconnect behavior, remains deferred until Phase 1 and the required Phase 3 backend work are complete.
- Simulator accounts: ten seeded complainants, four teams with two investigators and one forensic analyst per team, and four independent administrators. Seeded accounts share the documented simulator password. All simulator cases and user actions are browser-local; they are not inserted into MySQL.

## Standard-practice and SOP design requirements

Use recognized digital-evidence guidance as design input, then adapt it to the adopting institution's approved SOPs and applicable local law. Guidance is not a substitute for legal authority, qualified personnel, or agency approval. In particular:

- Preserve source context and integrity; document collection and analysis methods, tools and versions, timestamps/time zones, errors, and any deviations.
- Maintain a chronological chain of custody identifying the evidence item, each custodian, transfer time, purpose, condition, and storage location.
- Hash acquired files/images with a suitable modern cryptographic algorithm, store hash records securely, and verify integrity after acquisition and transfer. Preserve an original and use controlled working copies for examination.
- Use the least invasive collection method consistent with authority and investigative need. Document potential changes caused by live collection; seek legal counsel or supervisory guidance when authority or scope is unclear.
- Keep complete contemporaneous notes and reproducible examination records; separate source data, observations, interpretation, and conclusions; use trained personnel and appropriate peer/supervisory review.
- Apply restricted access, secure storage, retention controls, and documented disposition. Preserve relevant records and audit history even when an evidence object is lawfully disposed of.
- Treat guidance as versioned and re-check current documents and local policy before implementing operational procedures.

Reference material (guidance, not a declaration of compliance):

- NIST, *Digital Evidence Preservation: Considerations for Evidence Handlers* (NIST IR 8387): https://doi.org/10.6028/NIST.IR.8387
- SWGDE, *Best Practices for Computer Forensic Acquisitions*: https://www.swgde.org/documents/published-complete-listing/17-f-002-2-1/
- SWGDE, *Best Practices for Digital Evidence Collection*: https://www.swgde.org/documents/published-complete-listing/18-f-002-2-0/
- SWGDE, *Best Practices for Acquiring Online Content*: https://www.swgde.org/documents/published-complete-listing/21-f-001-best-practices-for-acquiring-online-content/
- UNODC, *Cybercrime Module 6: Handling of Digital Evidence*: https://www.unodc.org/e4j/en/cybercrime/module-6/key-issues/handling-of-digital-evidence.html

## Implementation conventions

- **Credential-file restriction:** Never open, read, print, inspect, parse, or otherwise access `local-db.properties`. It may contain sensitive user-provided data. You may preserve its path in configuration and keep it ignored by Git, but do not access its contents.
- Keep Java code under `backend/src/main/java/com/cybercrime/casemanagement` and separate controllers, DAOs, models, services, and utilities.
- Keep browser assets under `frontend/assets/` and protect server-only resources under `frontend/WEB-INF`.
- Use parameterized JDBC statements. Do not concatenate untrusted input into SQL.
- Keep secrets, credentials, and real case data out of source control, examples, and logs.
- Enforce access control on the server and record auditable actions for sensitive case and evidence operations.
- Update `README.md` when setup or supported behavior changes in an explicitly authorized phase.
