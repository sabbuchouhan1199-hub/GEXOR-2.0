# 03 — V1 Technical Specification
Status: Draft 0.1 | Sources: 01, 02

## Logical architecture
Android UI -> Chat/configuration state holders -> Chat use case -> AIProvider contract -> Gemini adapter -> provider HTTPS API.
Credential repository and configuration repository are infrastructure dependencies. UI cannot construct network requests or log credentials. Keep the domain contract Kotlin-only where practical. Start with one app module and package boundaries; no mandatory DI framework or separate backend. Proposed dependencies must be verified against the actual Android toolchain before pinning.

## Proposed provider contract (illustrative, not implementation)
- ProviderId, ModelId, Message(role, text), ChatRequest(model, ordered messages), RequestId.
- AIProvider.stream(request): Flow<ProviderEvent>; events: TextDelta, Completed, Failed. Cancellation via coroutine cancellation and underlying network call.
- Credential access is injected into adapter, not included in UI state or domain messages.
- Normalized failure kinds: Offline, Timeout, Authentication, InvalidModel, RateLimited, ProviderUnavailable, MalformedResponse, Unknown.
- Gemini-specific request/response formats live solely in its adapter. Future providers implement the same contract; a universal URL field alone does not make incompatible APIs supported.

## State and lifecycle
Idle -> Sending -> Streaming -> Completed/Failed/Canceled. Exactly one terminal transition per request ID. Cancel/late-event races must not mutate a newer request. Screen state survives configuration changes via lifecycle-aware state holder; no hidden retries on process death. Network I/O off main thread, bounded response size and timeouts, cooperative cancellation. Avoid background services or WorkManager unless later requirements justify them. Proposed single in-memory conversation; no Room requirement unless persistent history is approved.

## Security and data
HTTPS with platform certificate validation, no cleartext traffic or trust-all certificates. User key encrypted at rest with a key protected by Android Keystore; Keystore protects the encryption key, not arbitrary text directly. Exclude credential storage from backup and logs; handle invalidated/unavailable keys by requesting reconfiguration. Store only non-secret model/provider preferences separately. Do not expose raw provider payloads or include keys in URLs, analytics, crash reports or source. Use synthetic test credentials. Disclose that chat text is sent to the selected external provider and that local storage does not guarantee provider-side privacy.

## Decisions / verification
D01-D06 in scope document remain pending. Verify official Gemini protocol, streaming parsing, authentication header, supported models, limits and applicable terms at implementation time. Verify SDK, Kotlin, Gradle/AGP and dependency compatibility before selecting versions. Compose/XML, HTTP library, persistence implementation and exact package namespace are not locked. No current external API compatibility or build claim is made in this draft.
