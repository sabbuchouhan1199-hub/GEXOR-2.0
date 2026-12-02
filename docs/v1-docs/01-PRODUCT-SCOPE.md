# 01 — V1 Product Scope
Status: Draft 0.1 — founder review required | 2026-12-02

## Purpose
GEXOR remains a provider-independent AI runtime and personal workspace. V1 is only the native Android foundation, not the full runtime vision. Success means a user can launch GEXOR, configure a supported AI provider and model, send a message and receive an AI answer.

## Agreed scope
- Native Android application written in Kotlin, not a web wrapper.
- Branded splash with GEXOR logo and wordmark.
- Minimal chat interface with a message composer and left drawer.
- Drawer provides provider and AI integration configuration.
- Common provider contract with one initial Gemini adapter; manual model selection, streaming and secure local credential handling are proposed details endorsed in the provider discussion, subject to review of this baseline.
- No mandatory GEXOR server for V1; requests go to the configured provider.

## Non-goals
No intent classification, automated prompt enhancement, long-term memory, retrieval, knowledge/file ingestion, automatic model routing/fallback, token optimization, cost dashboard, accounts, team administration, cloud sync or distributed infrastructure. No on-device model inference. Do not claim the full GEXOR runtime is delivered.

## Proposed small defaults requiring review
Single active provider profile and current chat; multi-turn context only within the active conversation; a New chat action resets that conversation. Persistent chat history, multiple profiles and offline sync are excluded unless explicitly approved. No account or login. Internet is required for AI responses, but app shell/configuration remains usable offline. Provider failures are visible and never silently switched or retried.

## Decisions pending
D01 UI toolkit (Compose or XML Views); D02 minimum/target SDK and build toolchain; D03 final brand asset and theme; D04 exact Gemini model identifier, configuration/test behavior and current API contract; D05 session persistence and context budget policy; D06 device/toolchain verification and distribution/signing policy. These must be resolved or scoped out before dependent implementation. Provider access is subject to provider terms, eligibility and quota; do not embed shared credentials or bypass provider restrictions.

## Acceptance
All mandatory tests in Document 06 pass on the approved device/build environment; no credential leaks; user can complete the core journey. See [legacy summary](../GEXOR-LEGACY-SUMMARY.md) for future vision, not V1 requirements.
