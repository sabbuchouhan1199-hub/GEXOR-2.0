# 02 — V1 Functional Requirements
Status: Draft 0.2 | Source: 01-PRODUCT-SCOPE.md

| ID | Required behavior |
|---|---|
| V1-F01 | Launch displays GEXOR branding then transitions to chat without artificial delay; no login required. |
| V1-F02 | Chat displays ordered user and assistant messages, composer and send action; reject blank input. |
| V1-F03 | Left drawer opens from accessible menu and closes by back/dismiss; provider configuration and saved conversations are reachable. |
| V1-F04 | Gemini configuration accepts a user-supplied credential and model identifier; mask credential, validate required fields, and allow replace/remove. No shared key bundled. |
| V1-F05 | Save valid local configuration; restore it on relaunch; distinguish saved from verified connectivity. |
| V1-F06 | Without valid configuration, sending is disabled or leads to actionable setup; no network request is made. |
| V1-F07 | Send one active request at a time through provider-neutral interface; preserve user text; disable duplicate submission during active request. |
| V1-F08 | Render provider text incrementally where supported, preserve order, and distinguish streaming, complete, canceled and failed states. |
| V1-F09 | Stop cancels local streaming and attempts upstream cancellation; ignore late events; do not guarantee provider billing stops. |
| V1-F10 | Handle offline, timeout, authentication, invalid model, quota/rate limit, malformed response and provider failure with safe actionable errors; preserve visible partial text. |
| V1-F11 | New chat opens a new conversation without deleting earlier chats; cancel or finish active request before switching. |
| V1-F12 | App rotation/recomposition must not duplicate dispatch or lose active state; process death preserves committed history, marks unfinished execution interrupted, and must not silently replay a request. |
| V1-F13 | Credential removal prevents new requests using that key; cancel active request before removal; never display key in chat, errors or diagnostics. |
| V1-F14 | Manual model change applies to future requests, not active execution; provider identity and selected model are visible. |
| V1-F15 | Persist local conversations and ordered messages; list and reopen saved chats after app restart, including offline. |
| V1-F16 | Rename a saved conversation without changing its message content. |
| V1-F17 | Delete a selected conversation and its local messages after explicit confirmation; cancel its active request and reject late writes. |
| V1-F18 | Offer system/light/dark monochrome theme choices; persist the preference and respect system theme when selected. |

## Conversation semantics (D05)
Persist accepted user messages and assistant execution state. Save completed responses and bounded partial checkpoints; after process death show last committed partial content as interrupted, not complete. Only completed turns from the selected conversation enter multi-turn requests; include current user message exactly once. Failed/canceled/interrupted output remains visible but is excluded from future provider history by default. Never include other chats automatically. Set bounded context policy before implementation; when limits are reached, show actionable guidance rather than silently dropping user intent.

## Configuration validation
Nonblank key and model are local validation only. A real provider test, if approved, must be explicit, bounded and disclose possible usage. No test call on every launch. Never treat an untested saved key as verified.
