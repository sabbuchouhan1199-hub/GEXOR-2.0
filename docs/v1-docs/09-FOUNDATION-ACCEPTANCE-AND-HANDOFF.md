# 09 — V1.0.1 foundation acceptance and phase handoff

Status: accepted for progression to the next V1 phase, based on automated and available physical-device evidence. This is not a claim of comprehensive security certification, production readiness or full provider integration.

## Immutable release baseline

| Item | Evidence |
|---|---|
| Display version / Android versionCode | 1.0.1 / 123 |
| Source commit | 7543338cfc0c86a627200fc6971d73c508b3b9cc |
| Signed release | [build-123](https://github.com/sabbuchouhan1199-hub/GEXOR-2.0/releases/tag/build-123) |
| CI | [47349230767](https://github.com/sabbuchouhan1199-hub/GEXOR-2.0/actions/runs/47349230767), build and publish successful |
| Device evidence | [Private build-123 reports](https://github.com/sabbuchouhan1199-hub/GEXOR-CGDS/tree/cb2a3d4aa7ff930eb059fc226ff58b519c2ec6f4/reports/build-123) |
| Device observation | Android 11 (API 30); 2026-12-04 14:09:50.235–14:10:40.992 UTC (19:39:50–19:40:40 IST) |

## Work completed

- Native Kotlin/Compose foundation: launch branding, Welcome chat, navigation drawer, appearance and integration settings.
- Provider-neutral offline streaming, Send/Stop, partial output handling, new-chat confirmation, bounded current-session context and output.
- Android Keystore AES-GCM encrypted Gemini and report credentials; explicit replacement/removal and recovery of saved report connection.
- Signed in-app update with monotonic build code, package/signature/digest/size verification, Android installer consent, persistent settings and queued reports.
- Private diagnostics with bounded local queue, retry-safe uploads, build and version stamped at capture, legacy path compatibility and explicit local deletion.
- GitHub-based build and distribution, pinned actions updated to Node24-compatible versions, Gradle 8.13 verified wrapper bootstrap, lint and regression tests, OSV runtime dependency scan and source hygiene gate.
- Three-repository sanitation: active requirements separated from original long-term architecture, private report handling documented, 95 existing files scanned for common credential patterns (no matches), existing historical evidence and signing identity preserved.
- V1 display version centralized in VERSION (1.0.1). Build 122 retains its historical display version 1.1.0; build codes never reset.

## Acceptance evidence

| Gate | Result |
|---|---|
| Build 123 source hygiene, compilation, lint, signing and publication | PASS |
| JVM tests | 10/10 passed |
| Android instrumentation | 15/15 passed |
| Resolved Maven runtime dependency scan | 103 components; zero OSV advisory matches at scan time |
| Minimum Android API 26 launch | PASS |
| Live updater | CI downloaded and installed published build 122 through the in-app updater; then signed build 123 upgrade retained data |
| Both encrypted credentials after signed upgrade and cold restart | PASS in CI |
| Build 123 event stamping | PASS in CI and physical reports |
| Physical startup and relaunch | Two process starts, both reached chat screen |
| Physical Gemini credential restoration | Two credential_check_SAVED events |
| Physical offline chat | One send, streamed and completed; ~356 ms first stream, ~1.41 s completion |
| Physical diagnostics | Two batches, 29 events, all labelled build=123 version=1.0.1; same installation ID as build 122 |
| Recorded crashes / failed chat events | 0 / 0 in this snapshot |

Build 122 physical testing also established 5 offline requests (3 completed, 2 stopped), theme changes, keep/discard, saved credential operations and build-labelled upload; owner explicitly confirmed GitHub token was not re-entered for build 122. Build 123 uploads confirm working report connection, but do not independently prove no token re-entry on that particular update. Build 123 is a targeted physical smoke test, not a full repeat of every build 122 interaction. No live Gemini API integration or persistent cross-chat history is claimed.

## Residual limitations and controls

- Branch protection deliberately excluded by owner.
- Original signing-key offline backup has not been independently verified; do not rotate the signing identity.
- Common-pattern scan covered the inspected repository snapshots, not all Git history, arbitrary secret formats or every vulnerability. OSV results are time-bound and cover resolved Maven runtime modules, not every build or native dependency.
- Device event logs are not full logcat or resource profiling; no recorded crash does not prove universal defect absence.
- No production/fleet readiness or 10/10 security claim. The baseline supports personal APK development and the next V1 increment.

## Handoff

Foundation implementation and observed smoke/regression gates are closed. Next development milestone: 1.0.2, still V1. UI/UX changes and subsequent feature work belong to V1 through the owner-directed 1.10.10 milestone; V2 requires separate approval. Retain the current signing identity, monotonic versionCode, credential vault format and diagnostic separation. New scope must be agreed before implementation, then validated with CI and matching build-labelled device evidence. This documentation-only closure does not change the released APK or trigger a new build.
