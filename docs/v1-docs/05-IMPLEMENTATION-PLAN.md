# 05 — Implementation Plan
Revision 0.3 | P0 granted 2026-12-02.
| Phase | Deliverable / gate |
|---|---|
| P0 | Reconcile docs, pin initial stack, minimal Compose probe, GitHub Actions build and APK delivery verification. |
| P1 | Branded splash, Welcome chat, drawer, appearance and input shell; device install. |
| P2 | Provider-neutral contract, fake stream/state tests, encrypted local config. |
| P3 | Verify permitted Gemini API/default model, implement streaming, Stop, bounded current context and errors. |
| P4 | OPPO A54 testing and fixes; lifecycle/security checks. |
| P5 | V1 acceptance, personal APK, status evidence. |
No persistent history, retry or backup. No unrelated features. GitHub source + cloud CI only; user tests APK on device. No keys in commits or logs. P0 probe not product implementation. Record blockers and actual CI evidence; do not mark successful from configuration alone.
