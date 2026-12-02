# 04 — V1 UI/UX Design
Status: Draft 0.2 | Sources: 01, 02

## Screens
1. Splash: centered approved GEXOR logo and wordmark, native launch transition, no forced timer. Use placeholder asset only during development.
2. Chat: top bar with drawer icon and GEXOR identity, optional selected provider/model indicator, scrollable conversation, bottom text composer with Send or Stop. Empty state explains setup if missing and invites a message if configured.
3. Left drawer: GEXOR heading, New chat, saved conversation list (most recently updated first), rename/delete actions, AI integration entry, active provider/model summary; closes on outside tap/back. Selecting a saved conversation reopens its messages.
4. Integration settings: provider (Gemini initially), masked credential entry, model ID, Save and Remove. Show not configured / saved-unverified / verified only when evidence exists. Explain external data transfer and potential provider usage; never expose existing plaintext key.

5. Appearance: system/light/dark monochrome preference; retain selection across relaunch.

## Interaction states
Blank input: send unavailable. Missing configuration: visible setup action. Sending/streaming: progress with stop; no double submit. Completion: text remains readable. Failure: safe error and explicit retry by user action; partial text visibly incomplete. Offline: app remains navigable and saved chats are readable. New chat preserves older conversations; confirm destructive deletion, never require confirmation merely to open a new chat. Interrupted responses are labeled incomplete; prevent late writes to deleted conversations. Back closes drawer first; unsaved configuration edits should not be discarded silently.

## Layout and accessibility
Native responsive layout, keyboard/IME insets, system bars, readable text scaling, contrast, accessible labels, predictable focus and minimum 48dp interactive targets as proposed design target. Do not rely on color alone. Support portrait; verify rotation does not duplicate sends. Render text safely; no HTML execution. Adaptive monochrome direction approved: near-black/white surfaces with readable grayscale hierarchy; system theme default, explicit light/dark override. Final logo, precise palette, typography and layout remain pending; UI toolkit selected only after environment verification. No mockup presented as final visual design.
