# 06 — V1 Testing and Acceptance
Status: Draft 0.1 | No tests executed

| Test | Requirements | Expected evidence |
|---|---|---|
| T01 Launch and navigation | F01-F03 | Logo/wordmark, chat and drawer accessible on approved device |
| T02 Config CRUD | F04-F05,F13-F14 | Masked entry, save/relaunch, change/remove; no plaintext key exposed |
| T03 Input and setup guard | F02,F06,F07 | Blank/unconfigured sends blocked; one dispatch per accepted send |
| T04 Stream order | F07-F08 | Fixture deltas ordered; single complete terminal state |
| T05 Cancel race | F09,F12 | Stop cancels local call, late chunks ignored, no duplicate terminal |
| T06 Error matrix | F10 | Offline, auth, model, quota, timeout, malformed and server failures safely mapped |
| T07 Conversation reset | F11 | Proposed reset behavior; active request cannot leak into new chat |
| T08 Lifecycle | F12 | Rotate/recreate without duplicate dispatch; process death does not replay |
| T09 Provider/model isolation | F14,F07 | Manual model used on next request; UI depends on common contract |
| T10 Secret safety | F04,F13 | No secrets in source, logs, URL, backup or test evidence; invalidated key recovery |
| T11 Accessibility and resource checks | F01-F03,F08 | Screen reader labels, text scaling, keyboard, responsive scrolling; no main-thread network |
| T12 Real journey | F01-F10,F14 | Install, configure permitted Gemini account/model, send, stream, stop/error as applicable |

Use unit tests for contracts/state; controlled HTTP fixtures for adapter parsing; Android device/instrumented tests for UI/storage/lifecycle. Live smoke test requires authorized provider access and known potential charges; never expose actual key. Record device/OS, build commit, test date, expected/actual and pass/fail. Establish measurable resource targets after D06 device verification; no invented performance targets.

Release gates: approved scope and decisions, build/install succeeds, mandatory tests pass, no unresolved critical security/data-loss defects, limitations recorded, founder acceptance. A blocked live test means provider integration is not verified, not a pass. Proposed F11 tests become mandatory only if approved.
