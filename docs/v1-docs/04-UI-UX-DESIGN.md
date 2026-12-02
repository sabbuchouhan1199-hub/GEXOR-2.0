# 04 — V1 UI/UX Design
Status: Draft 0.1 | Sources: 01, 02

## Screens
1. Splash: centered approved GEXOR logo and wordmark, native launch transition, no forced timer. Use placeholder asset only during development.
2. Chat: top bar with drawer icon and GEXOR identity, optional selected provider/model indicator, scrollable conversation, bottom text composer with Send or Stop. Empty state explains setup if missing and invites a message if configured.
3. Left drawer: GEXOR heading, New chat (proposed), AI integration entry, active provider/model summary; closes on outside tap/back. No history list unless persistence is approved.
4. Integration settings: provider (Gemini initially), masked credential entry, model ID, Save and Remove. Show not configured / saved-unverified / verified only when evidence exists. Explain external data transfer and potential provider usage; never expose existing plaintext key.

## Interaction states
Blank input: send unavailable. Missing configuration: visible setup action. Sending/streaming: progress with stop; no double submit. Completion: text remains readable. Failure: safe error and explicit retry by user action; partial text visibly incomplete. Offline: app remains navigable. Back closes drawer first; unsaved configuration edits should not be discarded silently.

## Layout and accessibility
Native responsive layout, keyboard/IME insets, system bars, readable text scaling, contrast, accessible labels, predictable focus and minimum 48dp interactive targets as proposed design target. Do not rely on color alone. Support portrait; verify rotation does not duplicate sends. Render text safely; no HTML execution. Branding, palette, typography, exact layout and UI toolkit pending founder review. No mockup presented as final visual design.
