# 05 — V1 Implementation Plan
Status: Draft 0.1 — not authorization to start coding

| Phase | Deliverable | Exit evidence |
|---|---|---|
| P0 | Approve scope and D01-D06; verify toolchain/provider documentation | Decision record and compatible build configuration |
| P1 | Minimal Kotlin Android shell, branded launch, chat and drawer | Debug build/install; F01-F03 UI checks |
| P2 | Provider-neutral contracts, fake adapter and state machine | Unit tests for F06-F12, no live credentials |
| P3 | Local secure credential/configuration storage and settings | F04-F05/F13-F14 tests, backup/log review |
| P4 | Gemini adapter, bounded HTTPS streaming and error mapping | Fixture tests and permitted live smoke test F07-F10 |
| P5 | Integrate conversation, lifecycle, cancel and proposed New chat | F02/F08-F12 end-to-end and rotation checks |
| P6 | Acceptance and release readiness | Document 06 evidence, known limitations, founder review |

## Change discipline
Small commits by phase; no unrelated refactors, future engines or dependencies without approval. Resolve contract uncertainties before coding the dependent adapter. Test with fake provider first. Never commit real API credentials, signing keys, private chats or logs. If toolchain/device limitations block a phase, record the blocker in Document 07 rather than changing scope silently.
