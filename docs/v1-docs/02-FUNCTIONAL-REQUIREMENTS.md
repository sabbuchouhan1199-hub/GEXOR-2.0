# 02 — Functional Requirements
Revision 0.3 | F = V1-F prefix
| ID | Behavior |
|---|---|
| F01 | Native launch shows G then GEXOR branding before Welcome; no artificial long wait. |
| F02 | Ordered user/assistant text, prompt input, blank input blocked, Send action. |
| F03 | Top-left drawer opens/closes accessibly; AI integration, New chat, active provider/model and appearance available. |
| F04 | Gemini credential entry masked, save/replace/remove; no bundled key. |
| F05 | Restore encrypted credential and nonsecret configuration; saved does not imply verified. |
| F06 | Missing configuration prevents dispatch and shows setup guidance. |
| F07 | One active request; preserve user wording, no duplicate sends. |
| F08 | Stream ordered deltas, distinguish complete/partial/failed/canceled. |
| F09 | Send becomes Stop during request; cancel local call and attempt upstream cancellation, ignore late events; no billing guarantee. |
| F10 | Safe popup for network, timeout, authentication, model, quota and malformed/provider errors; preserve visible partial output; no retry button. |
| F11 | New chat clears temporary conversation after confirmation if needed; stop active execution first. |
| F12 | Rotation/navigation do not duplicate dispatch; continue while process and network survive; no replay after process death. |
| F13 | Remove key prevents future use; cancel active call first; never expose secret. |
| F14 | Default economical supported Gemini model shown; model identifier chosen at integration verification; no automatic routing. |
| F18 | System/light/dark monochrome preference persists. |
F15–F17 (persistent history, rename/delete) deferred, IDs reserved.
## Context
Include the current input once, along with bounded recent turns in this provider session. After the user presses Stop, include the original prompt and visible reply in the next turn. For a long stopped reply, keep its ending within the context budget. Failed or empty replies are excluded. No persistent history or automatic retry. No background service guarantee. Provider test, if included, is explicit and may consume quota.
