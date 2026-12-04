# 03 — Technical Specification
Revision 0.3 | P0 candidate, actual compilation required.
## Initial toolchain
AGP 8.13.2; Kotlin and Compose compiler plugin 2.3.0; Gradle 8.13; JDK 17; compileSdk/targetSdk 36; minSdk 26. Compose BOM 2025.12.00, activity-compose 1.10.1 as initial pins to verify. GitHub Actions ubuntu runner, setup-gradle with pinned Gradle distribution (no local IDE or wrapper required for initial probe). Source: https://developer.android.com/build/releases/agp-8-13-0-release-notes and https://developer.android.com/develop/ui/compose/setup-compose-dependencies-and-compiler . Single app module, com.gexor.runtime, version 1.0.0-alpha.1/code 1.
## Layers
Compose UI -> lifecycle-aware state holder -> chat use case -> AIProvider stream contract -> Gemini HTTPS adapter. Credential/config repositories injected; no server required. Contract uses request ID, model, ordered messages; Flow events delta/completed/failed; cancellation propagates to network. Provider formats isolated. HTTP client and exact current API/model chosen and verified in P3.
## Lifecycle
Idle/Sending/Streaming/Completed/Failed/Canceled. Exactly one terminal result per request ID; late chunks ignored; bounded network/timeouts, no main-thread I/O. Keep temporary conversation in memory only; no Room/database, no chat history or backup in V1. Rotation state holder; process death loses transient chat and never resends. Context size policy set before integration.
## Security
HTTPS, platform certificate validation; key encrypted using Android Keystore-protected AES key, app-private ciphertext; no backup, logs, URLs, crash telemetry, source or build secrets. Nonsecret theme/config separate. Key transmitted only to authorized provider authentication. Disclose chat transfer to external provider. No real credentials in CI. Provider eligibility/terms and supported economical default model must be verified before testing.
## APK
Debug-signed probe for personal testing only. Hosted runner debug key may change between builds, so upgrade can require uninstall; warn of data loss. Stable release signing is a later separately approved decision. GitHub Actions artifact (ZIP with APK), optional direct prerelease APK attachment after successful build if permissions allow. No binary committed to source tree. No claim of build success until workflow evidence.

## Current validated engineering baseline (2026-12-04)
The earlier P0 text is historical. Build 122 was signed and published with the verified Gradle 8.13 wrapper bootstrap, Android API 26 smoke and Android 11 integration tests. The currently active provider is offline demo; no live Gemini requests are made. Signed updates preserve app data and encrypted credentials. Build-labelled diagnostics sync only to the private repository. New releases read VERSION; see document 08. Keep existing applicationId and signing identity. Do not infer full production readiness from the baseline tests.
