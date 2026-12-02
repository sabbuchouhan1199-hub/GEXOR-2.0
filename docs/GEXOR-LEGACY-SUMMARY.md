# GEXOR Legacy Knowledge Summary
**Status:** Historical reference — pending founder review; not an approved GEXOR 2.0 specification.
**Prepared:** 2026-12-02. **Source:** [gexor-docs](https://github.com/sabbuchouhan1199-hub/gexor-docs/tree/1c8b628814cc0a359c86319a4ca9599bbf1a4143), Documents 01–15. This is a consolidated, selective review of section inventories and extracted source passages, not a full requirement-by-requirement audit. Earlier inspection of gexor-app README and release evidence supplements Document 15; the old application is no longer visible in the current repository listing.

## 1. Product foundation (01 — PRD)
GEXOR was conceived as a provider-independent AI workspace and runtime, not a foundation model. Users bring supported provider credentials; GEXOR adds continuity, context, prompt preparation, routing, cost control and structured memory. Its thesis is that user-owned context should survive provider changes. Target users included independent builders, founders, freelancers, analysts and AI power users. Core principles: relevant context over maximum context; structured memory over raw history; transparent, reversible automation; user ownership; privacy; latency and quality preservation; focused MVP. The PRD also covers onboarding, journeys, business model, metrics, assumptions, risk, release milestones and governance. Do not assume legacy commercial strategy or team features remain appropriate for a native personal app.

## 2. Functional baseline (02 — FRS)
The legacy register uses stable requirement IDs, priorities, dependencies, acceptance criteria and an error catalogue. Major families:
- Identity: registration, authentication, recovery, sessions, sensitive-action reauthentication and credential lifecycle.
- Organizations/workspaces: personal workspace, memberships, permissions, isolation of all owned resources.
- Projects/conversations/messages: create, organize, list, search, archive, restore, delete, ordered messages, execution status, cancel/retry/regenerate.
- Runtime: direct and enhanced routes, effective configuration, classification, context retrieval, prompt preparation, budget, dispatch, finalization and durable evidence.
- Memory: scoped records, candidate review, activation/deactivation, search, provenance, conflict handling and derived-index deletion.
- Providers: connect/test/revoke, catalog/model capabilities, user selection, eligibility and bounded authorized fallback.
- Streaming/files/search: ordered SSE, reconnect, parsing bounds, keyword/vector/hybrid retrieval and tenant filtering.
- Usage/admin: token estimates and actuals, spending ceilings, rate limits, audit, export, deletion, knowledge records, notifications and background work.
These are historical requirement families, not claims that every feature was implemented.

## 3. Quality baseline (03 — NFRS)
The old NFRS defines measurable latency for acceptance, preparation, first event, relay, retrieval, search, parsing, cancellation and queue dispatch; availability and degradation; durable acceptance, duplicate prevention and terminal consistency; capacity and backpressure; encrypted transport/storage, secret separation, least privilege, default deny; privacy, isolation, recovery, observability, maintainability, portability, accessibility, retention and governance. Exact server-oriented numerical targets must be revisited against real Android hardware, network and battery constraints. Reproducible tests and explicit measurement boundaries matter more than carrying over unvalidated numbers.

## 4. System architecture (04)
The conceptual components were client experience, edge/access, identity and authorization, workspace domain, runtime orchestration, context/memory/knowledge, prompt/token optimization, provider routing/gateway, streaming, file retrieval, usage/billing, background processing and operational controls. External providers are not the canonical memory store. Trust boundaries separate user and retrieved content, privileged operators, provider credentials, data stores and external calls. Scope is checked at service and persistence boundaries; deferred jobs must be source-versioned and idempotent. Cloud services, caches, queues, horizontal scale and separate admin plane were legacy deployment choices, not inherent requirements of the runtime.

## 5. Runtime pipeline (05)
Historical logical sequence:
1. Accept request, validate identity/scope and input, establish message/execution identifiers and idempotency.
2. Snapshot effective configuration; classify intent/task; decide direct, enhanced, retrieval, clarification or denial route.
3. Retrieve eligible conversation, memory, knowledge and file context; filter by scope, trust, relevance, recency, source version and token priority.
4. Construct provider-neutral prompt; reserve output and safety margin; select eligible provider/model; validate quotas and spending.
5. Persist dispatch evidence, call adapter, normalize provider stream, emit ordered events and maintain recoverable state.
6. Resolve cancellation, timeout, retry and late-event races; finalize one terminal outcome; reconcile usage and costs.
7. Preserve authorized snapshots and enqueue background work such as memory extraction, indexing and reconciliation.
Snapshot Lock: rapid messages use committed eligible context without waiting for invisible background work; an execution should not silently change its context after preparation. External calls must not be held inside database transactions. Ambiguous dispatch requires reconciliation rather than blind repetition. The old specification covers atomicity, concurrency, recovery, audit and latency boundaries.

## 6. Domain model (06)
Bounded contexts separate identity/workspace/membership, project/conversation/message, execution, context and prompt snapshots, memory/candidates, knowledge/files/retrieval, provider/model/connection/route, response versions/streaming, usage/quota/cost, background jobs, notifications, audit, export/deletion/recovery. Aggregate boundaries govern lifecycle and ownership; opaque stable IDs, versioned state and explicit relationships enable traceability. Derived indexes are not authoritative; deletion and restoration require propagation and eligibility checks. Preserve useful domain distinctions without automatically carrying over organizations, roles or server sessions.

## 7. Database (07)
Legacy model: authoritative transactional relational database plus object storage, rebuildable keyword/vector indexes, disposable cache, durable queue/outbox, protected audit and encrypted backups. Major tables include accounts/sessions, organizations/workspaces/memberships, projects/conversations/messages, runtime_executions, context_snapshots, prompt_snapshots, response_versions, stream_sessions, memories, memory_candidates, knowledge_sources/records, files/chunks, provider/model metadata, connections and route decisions, plus usage and lifecycle records. Workspace-aware keys and foreign keys, unique message sequences, execution idempotency, immutable snapshots, source versions and migration/restore tests prevent inconsistency. Monetary values use explicit currency and integer units; unknown costs remain unknown. Android storage, database library, encryption, migration and backup mechanisms are open design decisions.

## 8. Interfaces (08 — API)
Legacy versioned HTTP resources cover identity, workspace, project, conversation, runtime, memory, files, providers, usage, notifications, export/deletion and administration. Send-message atomically accepts the message and execution; status/cancel/retry/regenerate/stream are distinct operations. SSE uses ordered events and replay cursors. Idempotency keys, optimistic version checks, normalized errors, explicit scope, pagination and backward compatibility are central contract principles. The native app may replace internal HTTP with typed Kotlin interfaces and observable state while retaining provider protocol adapters. This is a redesign question, not an approved choice.

## 9. Core engines (09)
| Engine | Historical responsibility |
| --- | --- |
| Orchestrator | Stage progression, route, deadline, dispatch and durable finalization |
| Intent | Task type, complexity, confidence and route recommendation |
| Context | Eligible source manifest, ranking, trust, minimization, snapshot |
| Memory | Retrieval, extraction candidates, confirmation, lineage and conflicts |
| Knowledge/retrieval | Parse, chunk, index, rank, cite and remove deleted sources |
| Prompt | Preserve user intent and instruction precedence; delimit untrusted context |
| Token budget | Context limit minus output reservation, overhead and safety margin; deterministic pruning |
| Routing | Eligible provider/model, explicit selection, health/capability/cost policy and authorized fallback |
| Adapter/stream | Provider protocol translation, normalized events/errors, cancellation and terminal state |
| Usage/cost | Estimate, reserve, reconcile and distinguish unknown pricing |
| Background workflow | Scoped versioned jobs, leases, bounded retries, stale-write protection |
| Policy | Authorization, content trust, egress and lifecycle gates |
Engines were logical components, not mandatory microservices. Typed, versioned inputs/results carry IDs, scope, configuration/source versions, deadline, evidence, warnings and errors. Determinism is preferred except controlled external inference.

## 10. Security (10)
Legacy threat model includes isolation failures, credential theft, prompt injection, account takeover, unauthorized object access, malicious uploads, arbitrary network fetching, replay, supply-chain compromise, privileged misuse, backup leakage and denial of wallet/service. Controls: least privilege/default deny, scoped authorization, secret references and redaction, protected storage and transport, input bounds, untrusted document/provider output handling, authorized egress, versioned audit and secure release process. Never log keys, tokens, private prompts or memory contents. Native redesign must define device loss, app sandbox, key protection, backup exclusions, permissions, deletion and provider data-transfer disclosure; these are proposed review topics.

## 11. UX (11)
Familiar chat with progressive disclosure. Workspace/project navigation, conversation composer, provider/model status, streaming/cancel/retry, citations, usage/cost details, memory and candidate review, file processing states, settings and data controls. Preserve original user wording; show partial vs complete responses; make enhancement/routing explainable; enable memory inspection, correction and removal. Onboarding and provider setup must be actionable, not generic failures. Accessibility, responsive layouts, localization and safe destructive-action recovery are important. The legacy WCAG target and desktop navigation need native interpretation.

## 12. Quality assurance (12)
Layered unit/property, component, contract, integration, critical end-to-end, nonfunctional and operational tests. Use deterministic provider doubles by default and separately controlled live-provider integration. Critical coverage: isolation, idempotency, state machine and races, stream replay, snapshot consistency, memory provenance/conflict/deletion, provider fallback, usage reconciliation, file safety, exports and restore. Inject failures such as process death, duplicate/out-of-order events, timeouts and partial responses. Release requires evidence, not merely code existence. For Android add device lifecycle, migration, offline/network transitions, resource and accessibility testing as review candidates.

## 13. Delivery (13 — DevOps)
Legacy environment separation, locked dependencies, reproducible artifacts, CI lint/test/scan, signed provenance, controlled promotion, migration compatibility, rollback, backup/restore and secret-free logs. Cloud IaC, containers, autoscaling and private management plane were deployment-specific. Native release planning must reconsider Gradle, APK/AAB, signing, distribution, upgrade paths and device data migration; no build stack is approved by this summary.

## 14. Operations (14)
Historical service ownership, telemetry, SLI/SLO and error budgets, dashboards, actionable alerts/runbooks, incident severity and response, provider-failure separation, recovery/reconciliation and post-incident review. Track latency, execution outcome, stream reconnect, queue age, retrieval, usage reconciliation, export/deletion and restore. Diagnostics must avoid private content and credentials. A device-first product needs a proportionate diagnostics/recovery model rather than assuming an enterprise operations team.

## 15. Implementation history (15 — traceability)
Document 15 is an operational register, not a higher authority than Documents 01–14. It records an early app baseline af01968: provider adapter/error foundations, initial runtime, browser chat, authentication/workspace and SQLite persistence; streaming, context/prompt/memory and usage/jobs were then absent or incomplete. PWA and bridge demonstrations were verification-only. Its classifications separate implemented/verified, partial, prototype, not started and deferred. It requires code, tests, failure paths, documentation and evidence before declaring completion.
Later historical gexor-app inspection showed React/Vite + Fastify + TypeScript + SQLite; durable execution queue, SSE replay, session cookies, provider routing/fallback (Gemini, Ollama, llama.cpp/Qwen), usage, file extraction and backup scaffolding. The July 20 2026 v2.2.0 final evidence reported 27/32 acceptance items verified, 3 accepted limitations, 1 patch-deferred and 1 future item; 207/207 automated tests and build/typecheck passed. These were recorded results, not independently rerun; 84.4% applies to release acceptance, not overall vision. Single-node coordination, in-memory rate limits, lightweight Markdown, no OCR/dense embeddings and no production vault were known limits. Full structured long-term memory was not established by that release evidence. The two status sources represent different baselines and must not be conflated. Old target approvals remained pending.

## 16. Founder review register (proposals only)
| Topic | Suggested disposition for discussion |
| --- | --- |
| Provider independence, user-owned context, transparent routing | Preserve product thesis |
| Prompt, context, memory and execution contracts | Preserve concept; simplify and redesign |
| Workspace, project and conversation boundaries | Confirm personal vs multi-user scope |
| Cloud auth, tenancy, billing, admin plane | Reassess necessity; do not silently carry forward |
| External providers and local models | Decide supported providers, credentials and offline expectations |
| Local-first versus backend-assisted execution | Decide explicitly; native Android/Kotlin is the intended direction, not proof that every engine must execute on-device |
| Memory scopes, candidate consent, retrieval and deletion | Define exact behavior, privacy and failure cases |
| Queue, streaming, process death, cancellation | Redesign for Android lifecycle and OS constraints |
| Storage, UI toolkit, dependencies, SDK floor | Select after requirements and device constraints |
| Cost/quality optimization | Define policy, user control and unknown pricing behavior |
| MVP scope and acceptance | Reprioritize; no legacy feature automatically enters MVP |
| Release, telemetry, sync, backup/export | Define proportionate native strategy |

## 17. Governance for GEXOR 2.0
Historical knowledge only; no inherited approval. Founder review precedes fresh PRD, FRS, NFRS and dependent architecture/design. Maintain decision records, requirement IDs, cross-document traceability, test evidence and explicit changes. Do not start implementation from this summary alone. Keep proposed decisions distinct from historical facts. Review original documents for exact normative wording or quantitative criteria before reuse.

## Source index
All fifteen named documents are in the [legacy source repository](https://github.com/sabbuchouhan1199-hub/gexor-docs/tree/1c8b628814cc0a359c86319a4ca9599bbf1a4143). Sections 1–15 above follow their numerical order. Supplemental historical sources previously inspected: gexor-app README and docs/releases/v2.2/FINAL-EVIDENCE.md and KNOWN-LIMITATIONS.md. Those app files were not re-fetched after the repository listing changed.
