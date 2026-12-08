## User Input

> Migrate the Java com.sun.net.httpserver.HttpServer application in `C:\Users\admin\OneDrive\Desktop\JWP PROJECT` to an Apache Tomcat 10.1+ WAR using Maven, Jakarta Servlet 6.0, and Java 17; the user authorized proceeding without further clarification. Before any edits, inspect all project files (Java, HTML, CSS, JS, APIs/endpoints), inspect dirty state, and read/follow `C:\Users\admin\AppData\Roaming\Code\agentPlugins\vscode-synced-customization-agent-host-copilotcli-397244793\2003546562\rules\javaLspContext.instructions.md` before Java edits. Form an evidence-based plan from inspected source before changes. Preserve pages/UI/behavior and confirmed auth/queue/payment and persistence semantics; preserve `users.properties` if valid. Do not assume MySQL availability, invent features, or claim real payment processing. Implement safely in manageable stages, avoid destructive/unrelated edits. Verify no HttpServer remains and run feasible Maven build/tests; report actual commands/outcomes. Do not claim Tomcat deploy/runtime validation unless performed. Final report must provide inspection evidence and plan, complete exact new/modified file set, exact build/deploy instructions, test coverage/results, blockers, and whether Tomcat deploy was verified.

**Project started**: 2026-10-28T09:43:25Z

## Tasks

### Phase: Analysis & Baseline
- ⏳ t1 [pm] Inventory existing pages, endpoints, user flows, and observable behavior
- ⏳ t2 [architect] Inspect all Java/UI/API files and dirty state; document current architecture and evidence-based migration plan
- ⏳ t4 [devops] Prepare Java 17 and Maven toolchain for Jakarta Servlet 6.0 / Tomcat 10.1+ WAR

### Phase: Persistence Semantics & WAR Scaffold
- ⏳ t3 [dba] Verify existing persistence and users.properties semantics; document database assumptions and migration constraints [deps: t1, t2]
- ⏳ t5 [devops] Create Maven WAR scaffold for Java 17, Jakarta Servlet 6.0, and Tomcat 10.1+ [deps: t2, t4]

### Phase: Implementation
- ⏳ t6 [backend] Migrate HttpServer endpoints to Jakarta Servlets while preserving verified behavior [deps: t1, t2, t3, t4, t5]

### Phase: Dependency Security
- ⏳ t7 [backend] Scan and remediate Maven dependency CVEs via cve-remediation skill [deps: t6]

### Phase: Review & Smoke
- ⏳ t8 [security] Review migrated authentication, input validation, persistence, and payment-claim boundaries [deps: t6, t7]
- ⏳ t9 [architect] Run full Maven WAR build and independent startup/smoke verification [deps: t7]

### Phase: Runtime Validation
- ⏳ t10 [tester] Validate preserved behavior with feasible Maven/integration tests and document unverified infrastructure [deps: t8, t9]

### Phase: Feature Parity
- ⏳ t11 [pm] Sign off feature parity against the existing pages, endpoints, and behavior inventory [deps: t1, t10]

### Phase: Final Conformance
- ⏳ t12 [teamlead] Complete final conformance and evidence rollup [deps: t10, t11]
