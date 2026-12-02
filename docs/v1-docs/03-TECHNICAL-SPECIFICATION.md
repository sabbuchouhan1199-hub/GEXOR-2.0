# 03 — V1 Technical Specification
Status: Draft 0.2 | Sources: 01, 02

## Logical architecture
Android UI -> Chat/configuration state holders -> Chat use case -> AIProvider contract -> Gemini adapter -> provider HTTPS API.
Credential repository, configuration repository and conversation repository are infrastructure dependencies. UI cannot construct network requests or log credentials. Keep the domain contract Kotlin-only where practical. Start with one app module and package boundaries; no mandatory DI framework or separate backend. Proposed dependencies must be verified against the actual Android toolchain before pinning.

## Proposed provider contract (illustrative, not implementation)
- ProviderId, ModelId, Message(role, text), ChatRequest(model, ordered messages), RequestId.
- AIProvider.stream(request): Flow<ProviderEvent>; events: TextDelta, Completed, Failed. Cancellation via coroutine cancellation and underlying network call.
- Credential access is injected into adapter, not included in UI state or domain messages.
- Normalized failure kinds: Offline, Timeout, Authentication, InvalidModel, RateLimited, ProviderUnavailable, MalformedResponse, Unknown.
- Gemini-specific request/response formats live solely in its adapter. Future providers implement the same contract; a universal URL field alone does not make incompatible APIs supported.

## State and lifecycle
Idle -> Sending -> Streaming -> Completed/Failed/Canceled. Exactly one terminal transition per request ID. Cancel/late-event races must not mutate a newer request. Screen state survives configuration changes via lifecycle-aware state holder; no hidden retries on process death. Network I/O off main thread, bounded response size and timeouts, cooperative cancellation. Avoid background services or WorkManager unless later requirements justify them. Persistent local history is required by D05. Use a repository abstraction; Room/SQLite is the proposed implementation pending toolchain verification.

## Local conversation storage (proposed schema)
- Conversation: stable ID, title, createdAt, updatedAt. Message: ID, conversation ID, sequence, role, text, state, request ID (where applicable), createdAt. Unique conversation/sequence; foreign key with cascading deletion; index by conversation and update time.
- Transactionally accept user message and pending assistant record before dispatch; checkpoint partial text at bounded intervals, finalize once per request, mark unfinished records interrupted after process restart. Do not replay ambiguous requests. Never hold a transaction during a network call.
- List/reopen/rename/delete via repository; ensure cancellation and late events cannot recreate deleted data. Keep database app-private, exclude from backup by default pending review; verify migration and deletion behavior. No semantic memory, embeddings, cross-chat retrieval or cloud sync.
- Context comes only from selected conversation, bounded by a policy to be finalized; no API credentials stored in chat records.

## Security and data
HTTPS with platform certificate validation, no cleartext traffic or trust-all certificates. User key encrypted at rest with a key protected by Android Keystore; Keystore protects the encryption key, not arbitrary text directly. Exclude credential storage from backup and logs; handle invalidated/unavailable keys by requesting reconfiguration. Store only non-secret model/provider preferences separately. Do not expose raw provider payloads or include keys in URLs, analytics, crash reports or source. Use synthetic test credentials. Disclose that chat text is sent to the selected external provider and that local storage does not guarantee provider-side privacy.

## Decisions / verification
D01–D06 directions are approved as recorded in Document 01. Minimum SDK is API 26; compile/target SDK and versions pending verification. Theme is adaptive monochrome; personal APK is the initial distribution target. D01 toolkit selection is deliberately deferred until an environment probe. Verify official Gemini protocol, streaming parsing, authentication header, supported models, limits and applicable terms at implementation time. Verify SDK, Kotlin, Gradle/AGP and dependency compatibility before selecting versions. Compose/XML, HTTP library, persistence implementation and exact package namespace are not locked. No current external API compatibility or build claim is made in this draft.
