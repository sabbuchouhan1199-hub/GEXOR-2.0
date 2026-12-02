# 05 — V1 Implementation Plan
Status: Draft 0.2 — not authorization to start coding

| Phase | Deliverable | Exit evidence |
|---|---|---|
| P0 | Review revised baseline; verify environment, choose UI toolkit, pin compatible toolchain (minSdk 26), confirm provider protocol and remaining decisions | Decision record and compatible build configuration |
| P1 | Minimal Kotlin Android shell, branded launch, chat and drawer | Debug build/install; F01-F03/F18 UI checks |
| P2 | Provider-neutral contracts, fake adapter and state machine | Unit tests for F06-F12, no live credentials |
| P3 | Local secure credential/configuration storage, settings and persistent conversation repository/schema | F04-F05/F13-F18 repository and configuration tests, backup/log review |
| P4 | Gemini adapter, bounded HTTPS streaming and error mapping | Fixture tests and permitted live smoke test F07-F10 |
| P5 | Integrate persistent history drawer, new/open/rename/delete, lifecycle and cancel | F02/F08-F12/F15-F18 end-to-end, relaunch and rotation checks |
| P6 | Acceptance and personal APK distribution readiness | Document 06 evidence, known limitations, founder review |

P0 verification is a gate: compare minimal Compose and XML build feasibility on the actual phone-compatible toolchain, choose and document one, then verify dependency compatibility. Do not assume current versions or live provider eligibility. Personal APK signing/install path must be verified; no Play Store publication required.

## Change discipline
Small commits by phase; no unrelated refactors, future engines or dependencies without approval. Resolve contract uncertainties before coding the dependent adapter. Test with fake provider first. Never commit real API credentials, signing keys, private chats or logs. If toolchain/device limitations block a phase, record the blocker in Document 07 rather than changing scope silently.
