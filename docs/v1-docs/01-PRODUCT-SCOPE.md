# 01 — V1 Product Scope
Status: Draft 0.2 — decision directions approved; detailed baseline review required | 2026-12-02

## Purpose
GEXOR remains a provider-independent AI runtime and personal workspace. V1 is only the native Android foundation, not the full runtime vision. Success means a user can launch GEXOR, configure a supported AI provider and model, send a message and receive an AI answer.

## Agreed scope
- Native Android application written in Kotlin, not a web wrapper.
- Branded splash with GEXOR logo and wordmark.
- Minimal chat interface with a message composer and left drawer.
- Drawer provides provider and AI integration configuration.
- Common provider contract with one initial Gemini adapter (D04); manual model selection, streaming and secure local credential handling remain detailed design requirements pending baseline review.
- No mandatory GEXOR server for V1; requests go to the configured provider.

## Non-goals
No intent classification, automated prompt enhancement, long-term memory, retrieval, knowledge/file ingestion, automatic model routing/fallback, token optimization, cost dashboard, accounts, team administration, cloud sync or distributed infrastructure. No on-device model inference. Do not claim the full GEXOR runtime is delivered.

## Conversation scope and defaults
Persistent local chat history is approved (D05): new chat, reopen, rename and delete conversations; history survives relaunch. Only the selected conversation supplies multi-turn context. One active provider profile and one active execution at a time are proposed defaults; multiple profiles and offline sync are excluded. Intelligent memory is not part of V1. No account or login. Internet is required for AI responses, but app shell/configuration remains usable offline. Provider failures are visible and never silently switched or retried.

## Founder decision register — approved 2026-12-02
| ID | Approved direction | Remaining verification/design |
|---|---|---|
| D01 | Verify environment first | Select Compose or XML Views only after a phone-compatible build probe; no toolkit chosen yet |
| D02 | Minimum Android API 26 (Android 8.0) | Compile/target SDK and compatible Kotlin/Gradle/AGP versions |
| D03 | Adaptive monochrome theme: system/light/dark | Final logo, typography, exact colors and contrast verification |
| D04 | Universal provider contract + Gemini first | Current provider API/model compatibility, allowed access, validation and streaming |
| D05 | Persistent local chat history | Database implementation, retention/backup rules and bounded context policy |
| D06 | Personal APK testing first | Actual device, build/signing/distribution and test environment |

These directions are approved, not proof of technical feasibility. Remaining details must be verified before dependent coding. Provider access is subject to provider terms, eligibility and quota; do not embed shared credentials or bypass provider restrictions.

## Acceptance
All mandatory tests in Document 06 pass on the approved device/build environment; no credential leaks; user can complete the core journey. See [legacy summary](../GEXOR-LEGACY-SUMMARY.md) for future vision, not V1 requirements.
