# 06 — Testing & Acceptance
Revision 0.3 | No tests claimed yet.
| Test | Coverage |
|---|---|
| T01 | F01-F03 splash, Welcome, drawer and composer |
| T02 | F04-F05/F13 masked save/replace/remove, relaunch and encrypted storage |
| T03 | F06-F07 missing config, blank input, one dispatch |
| T04 | F08 ordered fake/live deltas, terminal state |
| T05 | F09 Stop/late-event race |
| T06 | F10 error popup, partial output, no retry control |
| T07 | F11 New chat clears temporary state safely |
| T08 | F12 rotation/navigation continue; process death no replay |
| T09 | F14 default model and provider contract |
| T10 | Secret safety and backup exclusion |
| T11 | Accessibility, input and UI resource checks |
| T12 | Permitted live provider journey, only if authorized access exists |
| T15 | F18 system/light/dark persistence and contrast |
| T16 | CI pinned stack build, minSdk 26, APK download and physical install |
| T17 | Temporary conversation only; no history or backup |
T13/T14 persistent history tests deferred. Fake provider and synthetic credentials first. Record commit, runner, device/OS, date and actual result. Debug-signature changes may require clean install; warn user. Release requires actual build, physical device tests, mandatory functional/security evidence and founder acceptance. No live API eligibility or provider compatibility presumed.

## Current evidence — 1.0.1 / build 123
The original revision 0.3 table describes planned tests, not current outcomes. See [09 — Foundation acceptance](09-FOUNDATION-ACCEPTANCE-AND-HANDOFF.md) for actual CI and device evidence, deferred coverage and limitations. Foundation gates are accepted for the next V1 increment; live provider and persistent history are not accepted features.
