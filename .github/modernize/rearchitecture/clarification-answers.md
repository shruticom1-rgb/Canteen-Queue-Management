---
schema: clarification-answers/v1
status: submitted
generated_at: "2026-10-28T09:40:35.110Z"
scope: [frontend, backend, generic]
questions_file: clarification-questions.json
---

# Rearchitecture Clarification Answers

## 🖥️ Frontend

- **F1** If any frontend framework change is intended, which target framework and major version should be used? The migration request otherwise says to preserve the existing pages and behavior.
  - answer: Keep the existing frontend unchanged
  - source: user
- **F2** Should a target component/UI library be introduced, or should the current HTML/CSS UI remain unchanged as requested?
  - answer: Keep existing HTML/CSS; do not introduce a component library
  - source: user
- **F3** If visual redesign or pixel-level reproduction is intended, provide screenshots/screen recordings or a staging URL. Otherwise confirm that the existing UI should simply remain untouched.
  - answer: No redesign requested; preserve existing pages and UI. No screenshot or staging URL was supplied.
  - source: user
- **F4** Should the current CSS and visual design be preserved without redesign? If not, specify a design system, token source, or visual reference.
  - answer: Preserve current CSS and visual design; no UI redesign
  - source: user
- **F5** Which accessibility standard should apply to any frontend changes?
  - answer: WCAG 2.1 AA
  - source: user
- **F6** Which browsers and versions should the preserved frontend support?
  - answer: modern evergreen (Chrome, Firefox, Safari, Edge — latest 2 major versions)
  - source: user
- **F7** What responsive layout strategy should be preserved or targeted?
  - answer: Preserve the current responsive layout and breakpoints
  - source: user
- **F8** Which internationalization locales should remain in scope?
  - answer: preserve current locales; keep existing i18n library if present
  - source: user
- **F9** Should any existing client-side state-management pattern be retained?
  - answer: No framework/state-management changes; preserve existing JavaScript behavior
  - source: user
- **F10** Should current URLs/navigation remain unchanged, and should any frontend routing library be introduced?
  - answer: Preserve existing pages and behavior; no frontend framework change is requested
  - source: user

## ⚙️ Backend

- **B1** Confirm the target backend/runtime: Apache Tomcat 10.1+ servlet WAR deployment using Maven and jakarta.servlet.
  - answer: Apache Tomcat 10.1+ servlet WAR (Maven, jakarta.servlet)
  - source: user
- **B2** Should all existing endpoints, requests, payloads, and observable response behavior remain compatible?
  - answer: must preserve
  - source: user
- **B3** Should this server migration leave existing database schemas/data untouched (no migration), or is a separate data migration required?
  - answer: TBD / assess in research phase
  - source: user
- **B4** Should the current authentication/authorization mechanism and users.properties semantics be preserved as-is, with no new auth framework?
  - answer: Preserve valid users.properties; exact auth mechanism to be confirmed from source inspection
  - source: user
- **B5** Are there explicit latency, throughput, or availability targets to meet, or should the migration match the current production baseline without regression?
  - answer: match current production baseline; no regression
  - source: user

## 📋 General

- **G1** Confirm the success criterion: preserve existing user-facing pages and behavior while migrating the Java server to the specified Tomcat WAR deployment, with evidence-based verification and no unsupported claims.
  - answer: Preserve existing pages and behavior; run feasible Maven tests/build; verify no HttpServer remains; do not claim unperformed Tomcat runtime verification.
  - source: user
- **G2** Confirm the explicit boundaries: do not invent MySQL features, claim real payment processing, delete unrelated files, prepare an unrelated Azure plan, or perform a broad assessment.
  - answer: Do not invent MySQL features or claim real payment processing; do not delete unrelated files; no unrelated Azure plan or broad assessment.
  - source: user
- **G3** How should existing tests be treated if present? The request asks to run feasible Maven tests/build; should all existing tests be required to pass, or may equivalent tests replace outdated ones?
  - answer: must pass
  - source: user
- **G4** Confirm the output location: modify the existing workspace in place rather than create a sibling project.
  - answer: in-place: C:\Users\admin\OneDrive\Desktop\JWP PROJECT
  - source: user
- **G5** Add any additional requirements, exclusions, dependencies, compliance rules, or operational constraints not already listed.
  - answer: None beyond the decisions listed in this specification.
  - source: user
