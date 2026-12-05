# 07 — Implementation Status
Revision 0.3 | 2026-12-02
| Area | Status |
|---|---|
| Founder scope / P0 | Approved |
| Documentation reconciliation | Updated revision 0.3 |
| D01 Compose + GitHub cloud build | Selected |
| D02 minSdk 26 / candidate stack | Cloud compilation verified |
| D03 adaptive monochrome / provisional branding | Selected |
| D04 universal + Gemini | Selected; API/model/eligibility verification pending |
| D05 temporary conversation only | Supersedes persistent history; deferred |
| D06 personal APK | Download, installation and launch confirmed by founder screenshot |
| P0 cloud build | Verified — run 46909017540 |
| P1 | Build verified. Founder confirmed the shell running on the target phone and reported checking the available functions. |
| P2 | Offline provider foundation and local key setup built and emulator-tested. OPPO A54 acceptance confirmed by founder on 2026-12-04. |
| P3 offline variant | Implementation submitted; CI and physical acceptance pending. Live provider deferred. |
| P4–P5 | Not started |
| P0 automated product tests | Not run |
P0 probe is not a completed product. Update evidence after actual workflow and physical install. No keys or personal chats in repository.

## P0 build attempt 1
Run 46908135825 (3d9db7c): Java and Gradle setup passed; SDK install failed with `sdkmanager: command not found` (127). Compilation and APK upload skipped. Corrective change: explicitly provision Android SDK using android-actions/setup-android@v3 before package install. Toolchain pins unchanged. Next build and device installation remain unverified.

## P0 build attempt 2
Run 46908581915 (486c3a7): SDK command-line tools provisioned, but setup-android@v3 failed because its default `packages: tools platform-tools` includes the unavailable legacy `tools` package. Verified the default in the upstream v3 action.yml. Set packages explicitly to `platform-tools`; retain the separate platform/build-tools installation and all language/build pins. Compilation and APK upload remain unverified.

## P0 build attempt 3 — success
Run [46909017540](https://github.com/sabbuchouhan1199-hub/GEXOR-2.0/actions/runs/46909017540), source commit e6302fb, completed successfully. Artifact GEXOR-P0-APK (ID 15618424473, ZIP 10422062 bytes, expiry 2026-12-16) uploaded. Artifact existence verified via GitHub API; physical download, installation and launch not yet verified. No product feature acceptance claimed. P0 device gate subsequently closed by founder screenshot (see below).

## P0 device acceptance — 2026-12-02
Founder supplied a screenshot of the installed app displaying `GEXOR` and `P0 • Build verification`, consistent with the P0 probe on the intended OPPO A54. Physical download/install/launch accepted on founder evidence; exact OS/build metadata, performance, rotation and other product tests were not independently measured. P0 gate passed. P1 ready; no P1 implementation in this commit. Screenshot retained in conversation only, not published to the public repository.

## P1 application shell

The founder authorized P1 against baseline `b46b44b`. Build identity is `com.gexor.runtime` version `1.0.0-alpha.2` (2). The runtime stores only the appearance preference. Draft and send feedback live in an activity ViewModel and expire with the process. Gemini is planned, with no active provider or model. The system launch surface carries the G and a brief wordmark reveal.

| Changed files (under app/src/main unless otherwise stated) | Purpose |
|---|---|
| AndroidManifest.xml, res/{drawable,mipmap-anydpi,mipmap-anydpi-v26,values,values-night} | Launch and app themes, original G, launcher resources, keyboard resizing |
| MainActivity.kt, ui/components/{Brand,LaunchBrand}.kt | Entry point, system bars and branding |
| ui/navigation/GexorShell.kt, ui/screens/{Welcome,Settings,ChatState}.kt | Drawer and back, temporary draft, guarded reset, integration status and appearance screens |
| data/preferences/Appearance.kt, ui/theme/GexorTheme.kt | Nonsecret preference and monochrome palettes |
| app/build.gradle.kts, app/src/test/java/com/gexor/runtime/ChatStateTest.kt | Version identity, splash compatibility library and draft regression tests |
| .github/workflows/android-build.yml | Existing SDK provisioning and build, P1 APK and verified SHA256SUMS |
| docs/v1-docs/07-IMPLEMENTATION-STATUS.md | Phase evidence and acceptance |

At build delivery, physical acceptance was pending on OPPO A54 / Android 11. Check cold launch and rotation, keyboard and large text, drawer tap/back, exact draft preservation after Send and settings navigation, cancel/confirm discard, all three themes and relaunch persistence. Debug signing can differ between hosted runners. Uninstalling an older build removes its local app data.

### P1 build and test evidence — 2026-12-02

First P1 attempt: [run 46912727163](https://github.com/sabbuchouhan1199-hub/GEXOR-2.0/actions/runs/46912727163) completed successfully for [34fe9ad](https://github.com/sabbuchouhan1199-hub/GEXOR-2.0/commit/34fe9ade888ac37847312463622066685cf7c5cd) on ubuntu-24.04. SDK setup, installation, `:app:assembleDebug`, `:app:testDebugUnitTest`, APK checksum verification and artifact upload succeeded. The three JVM tests cover whitespace-only drafts, repeated Send with exact text retention, and cancel/confirm discard. The source manifest and resource XML parsed successfully. Source manifest checks confirmed zero requested permissions, backup disabled and cleartext disabled.

[Download GEXOR-P1-APK](https://github.com/sabbuchouhan1199-hub/GEXOR-2.0/actions/runs/46912727163/artifacts/15624830907). Artifact ID 15624830907, ZIP size 10,500,348 bytes, expiry 2026-12-16. Contains `GEXOR-P1.apk` and `SHA256SUMS`. APK SHA-256: `a6069012ee2837881509e64b5d13741433cc1f285ee5eb5cd2e0714dea1f822f`.

Ready for founder testing. No emulator or P1 physical-device test was performed in this run. Device evidence received after delivery is recorded below.

### P1 founder device test — 2026-12-02

The founder reported checking the available P1 functions on the target OPPO A54 and supplied five screenshots. They show the branded Welcome screen, a multiline draft with the keyboard open and closed, Send visible above the keyboard, the open drawer, Appearance with Dark selected, and the integration screen showing Gemini planned, connection unconfigured and no active model. This closes the P1 physical install, launch and shell smoke-test gate on founder evidence.

Splash timing, rotation, discard/cancel, theme persistence after relaunch and TalkBack were not documented individually in this report. Screenshots and draft contents remain in the conversation only.

## P2 offline provider foundation — 2026-12-03

Founder authorized P2 after the P1 device check. Version `1.0.0-alpha.3` (3) adds a provider-neutral request/ordered-message/stream contract and single-active-stream session. Deterministic JVM fakes exercise ordering, completion, cancellation, duplicate starts, late events, truncated flows and failures with partial output. Live chat dispatch and model selection belong to P3. The Welcome composer retains its P1 draft behavior.

AI integration supports masked local key entry, save, replace and confirmed removal. The drawer reports local storage status. AES-GCM uses an Android Keystore key, a new provider-generated IV per write and an atomic file in app-private no-backup storage. Reopening the app checks that the stored value decrypts. Storage failures surface as unavailable. Only the typed entry is visible to the editor, always masked; previously saved values are never populated in it.

| Build | Result |
|---|---|
| [82bffe9](https://github.com/sabbuchouhan1199-hub/GEXOR-2.0/commit/82bffe9cbe6c42d6aa49807511506c28ec5b6e40) · [47002105464](https://github.com/sabbuchouhan1199-hub/GEXOR-2.0/actions/runs/47002105464) | APKs compiled and six JVM tests passed. Maven Central HTTP 429 blocked Gradle host-side instrumentation dependencies before Keystore tests ran. |
| [832a770](https://github.com/sabbuchouhan1199-hub/GEXOR-2.0/commit/832a7705c2f2dcdd969c344d450158737ccf7530) · [47002636476](https://github.com/sabbuchouhan1199-hub/GEXOR-2.0/actions/runs/47002636476) | Passed. The workflow installed both APKs on an API 30 x86_64 emulator and ran AndroidJUnitRunner via adb. Six JVM and two Android Keystore tests passed. The packaged debug APK passed the INTERNET-permission exclusion and checksum checks. |

The two emulator tests cover synthetic-key save, fresh store instance, randomized ciphertext on repeat save, replacement, removal, and rejection of tampered ciphertext. OPPO test pending: in AI integration save a dummy key, relaunch, check the saved/unverified drawer status, replace it, remove it, and relaunch to confirm it stays absent. The emulator results do not establish real provider access or physical-device behavior.

[Download GEXOR-P2-APK](https://github.com/sabbuchouhan1199-hub/GEXOR-2.0/actions/runs/47002636476/artifacts/15670701917). Artifact ID 15670701917, ZIP size 10,523,173 bytes, expiry 2026-12-17. Includes `GEXOR-P2.apk` and `SHA256SUMS`. APK SHA-256: `3a0ce77a26d6538a52374f266273fc8cdcfe1f6264be6de578e22d295e492582`.

## P3 offline variant — 2026-12-04
Founder confirmed P2 device testing and accepted offline development. Live Gemini integration is deferred due to provider eligibility. Version 1.0.0-alpha.4 introduces deterministic local streaming, temporary conversation, Stop, and guarded new chat. Input limited to 4000 characters and context to 19 messages. Existing dummy credential storage is retained; no INTERNET permission or external calls.

P3 first CI attempt (run 47197188853) failed Kotlin compilation in Welcome.kt: Compose semantics Role conflicted with provider Role. Corrected with explicit aliased provider import. [Android build #8](https://github.com/sabbuchouhan1199-hub/GEXOR-2.0/actions/runs/47197685902) passed and published the P3 offline APK.

### P3 offline device acceptance — 2026-12-04

The OPPO A54 recording shows a streamed demo reply reaching completion, Discard clearing the conversation, and a successful reply in the fresh chat. The founder separately confirmed that Stop halted an in-progress reply and Keep chat preserved existing messages. The P3 offline device check passed.

## V1 baseline and V1.1 reliability

Build 116 (1.0.0-alpha.8) is the founder-tested offline V1 baseline. Founder reported smooth operation on OPPO A54. Diagnostics sync was observed in the private repository. Signed APKs use the existing device-update identity. The updater performs automatic and manual release checks, verifies size, checksum, package, build and signing certificate, and hands installation to Android. Chat is still an offline demo. Network access supports updates and optional diagnostics.

V1.1 keeps temporary chat and sends only completed turns plus the current prompt to the provider. It queues diagnostic events on a background writer, rotates segments at about 32 KiB and batches the first scheduled upload for two minutes (actual timing depends on Android). Sealed segments use stable remote filenames and are removed after acknowledgement or verified identical replay. Build 116 journals reuse the persisted byte cursor and in-flight boundary before cleanup. Disconnected or offline events remain local until sync succeeds; extended offline storage depends on available phone space.

Expired credentials or missing repository access pause uploads until Reconnect. Disconnect cancels the report jobs. Successful update checks cache release metadata for 30 minutes; manual checks bypass the interval. Backup and transfer exclusions cover app data on Android 12+. Release CI runs debug/release lint, JVM and Android tests, an API 26 launch smoke test and an Android 11 signed upgrade with pending data, theme and report settings.

Physical V1.1 acceptance requires the owner to update the installed OPPO build, check retained theme and connection, test offline/relaunch and confirm new events arrive after reconnect. The V1 device result applies to build 116.

### P01–P06 reliability changes (2026-12-04; validation pending)

- P01: Live updater remains a release gate. Log HTTP/transport failures, retry unsuccessful automatic checks after a minute while foregrounded, and exercise manual retry in CI. Last failed run timed out before seeing an update banner; underlying connectivity/metadata cause is not proven.
- P02: Bound new diagnostic queue data to 4 MiB (preserve existing/in-flight segments; omit new entries at capacity). Explicit local queue deletion requires disconnect and confirmation. Existing remote reports and legacy data are not automatically deleted. GitHub is a personal-test backend, not a fleet telemetry service.
- P03: Pin workflow actions, query OSV for resolved Maven runtime components, preserve signing identity. Owner must configure branch protection, verify an offline signing-key backup and manage remote report retention. Dependency scan does not cover every build-tool or native vulnerability.
- P04: Bound stream output to 32,768 UTF-16 code units; over-limit output fails with retained partial text. Coalesce rapid UI publications; completed provider context limited to 24,000 code units including prompt, keeping whole recent turns. This is a conservative character budget, not model-specific token counting.
- P05: Official Gradle 8.13 wrapper launchers, pinned distribution digest and verified wrapper JAR bootstrap; binary not committed because the connected file API cannot read it. Run bash .github/scripts/bootstrap-wrapper.sh before ./gradlew. No provider, persistent history or architecture expansion in this reliability patch.
- P06: Regression tests for queue limits, context and stream size; existing release gate preserved. API 26 smoke also attempted after failures. Physical OPPO acceptance and successful latest CI publication remain required; do not mark V1.1 accepted until verified.

### P01–P06 CI follow-up
Run 47338477511 passed 10 JVM tests, 11 instrumentation tests, runtime dependency scan (103 components, zero advisory matches), signing, live download and installation of build 116, and API 26 smoke. Publication was blocked by a subsequent test timeout: the Android installer success dialog remained foregrounded during settings seeding. Explicitly dismiss Done and relaunch the installed app after confirming its version. Full upgrade/data retention and new release validation remain pending.

### V1.1 credential persistence follow-up — 2026-12-04
Build 120 CI passed and published, but the owner observed a GitHub reconnect prompt after updating. The existing encrypted vault and preference names are unchanged. HTTP 403/404 and temporary failures retain the token and keep retrying. A 401 marks the saved credential rejected without deleting it; periodic and explicit saved-token retry remain available, and success clears prior reconnect flags. UI displays whether the vault is actually readable independently of network status. Disconnect/replace remain explicit. Invalid/revoked/expired tokens, missing app data or lost Keystore keys cannot be recovered by this patch. Private repository enforcement remains intact. Added mocked transport regression coverage and signed-upgrade cold-start UI verification of both GitHub and Gemini credentials. Validation pending. Broader UI changes deferred to the next version.

### Build-scoped diagnostics — 2026-12-04
New app events record UTC timestamp, installed package versionCode (matching the release build), versionName and event code. Queue segments are separated by build at event creation. New remote reports use `reports/build-<versionCode>/<installation-id>/build-<versionCode>-<timestamp>-<uuid>.txt` and matching commit-message labels. Pending events from older tagged builds retain their original build on later upload. Existing unversioned remote files, sealed batches and legacy journal cursor paths remain untouched and must be treated as version unknown, not assigned to a newer build. No logs are deleted on publication; a build folder appears when events from that installed build successfully sync. Credentials and installation identity remain unchanged. Tests cover cross-build offline queues, retry idempotency, legacy paths, queue deletion and installed version stamping after signed upgrade. CI and physical device validation pending.

### Three-repository sanitation and V1 baseline (2026-12-04)
Build 122 (historical version 1.1.0), commit 940b895, Actions run 47345525633: 10 JVM and 15 Android instrumentation tests passed; 103 runtime components checked with zero OSV matches; signed upgrade, both encrypted credentials, API 26 launch and installed build stamping verified. Owner confirmed no GitHub token re-entry on Build 122; private build-labelled reports received. Current snapshot scan: 60 app files, 16 legacy documentation files and 19 private diagnostics files scanned for common token/private-key patterns with no matches. Not a full historical or comprehensive secrets scan. Node20 action warnings identified; pinned Node24-compatible actions, source hygiene check, version single source and repo documentation alignment implemented in this change. New display version 1.0.1 (higher build code) pending CI and physical verification. Branch protection excluded per owner; signing backup still not independently verified. V2 deferred until 1.10.10 and owner approval.

### Foundation closure — Build 123 / 1.0.1 (2026-12-04)
CI run 47349230767 completed successfully, including 10 JVM tests, 15 instrumentation tests, source hygiene, zero OSV matches across 103 runtime components, signed upgrade with both credentials readable and API 26 smoke. Physical build-labelled reports captured 29 events from 19:39:50 to 19:40:40 IST: two process starts, two saved Gemini checks, one successful offline stream, no recorded crashes or failed requests, two uploaded batches. Same installation ID as build 122. Owner confirmed no GitHub token re-entry on build 122; build 123 connection working, re-entry not independently recorded. Accepted for next V1 phase; residual security/backup and scope limitations documented in [09](09-FOUNDATION-ACCEPTANCE-AND-HANDOFF.md). Next milestone 1.0.2, not V2.

### P9 closure · V1.0.3 build 141 (2026-12-05)

Live Gemini and the word-by-word chat refinements passed the Oppo A54 checklist. See the [acceptance record](15-V1.0.3-LIVE-GEMINI.md) for CI, build-labelled diagnostics and device observations. Build 141 was the accepted personal baseline before V1.0.4.

### V1.0.4 closure · build 148 (2026-12-05)

Accepted personal baseline: build 148 / 1.0.4. Owner passed the Oppo A54 physical checklist, CI run 47491296396 passed and published the signed update, and matching private CGDS evidence was verified (3 batches, 96 events). Persistent history, conditional recall, reply usage and provider selection supersede the temporary-chat baseline. See [16](16-V1.0.4-LOCAL-HISTORY.md#final-personal-acceptance--5-december-2026-ist) for scope, limitations and evidence. No further version is authorized by this closure.
