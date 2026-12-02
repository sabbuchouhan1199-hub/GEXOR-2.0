# 01 — V1 Product Scope
Revision 0.3 | Founder direction approved; engineering defaults and validation recorded below.
GEXOR retains the original provider-independent runtime vision. V1 is a minimal native Android chat client, not the full runtime.
## In scope
Kotlin/Compose; G logo then GEXOR wordmark at launch, then Welcome chat screen; top-left drawer toggle; prompt input and Send/Stop button; drawer includes New chat, provider integration, active model status and appearance setting. Gemini first, universal provider contract, economical default model, live streaming, encrypted local credential, readable error popup. Personal APK downloaded from GitHub and tested on OPPO A54 (Android 11 reported; verify on device).
## Superseding decisions
D01 Compose, cloud build using GitHub Actions; no local IDE. D02 minSdk 26; proposed initial compile/target 36. D03 monochrome system/light/dark, provisional G branding and clean system typography. D04 universal + Gemini; default supported inexpensive model, exact ID and allowed access verified before live integration. D05 temporary current conversation only; previous chat retrieval, rename/delete history and persistent chat history deferred (supersedes earlier approval). D06 personal APK via GitHub; no Play publication. No backup feature.
## Behavior
Active conversation holds bounded context in memory. New chat clears it after confirmation if nonempty; no cross-chat retrieval. During streaming Send changes to Stop and cancels, not resumable pause. No retry control in V1. Response continues across ordinary rotation/navigation while process and connection survive; no guarantee after OS process death or network loss. Default title Welcome. No automatic fallback or retries. 
## Out of scope
Memory, intent, prompt enhancement, routing automation, file/knowledge features, cost dashboard, account, sync, on-device inference and dedicated backend. API access must comply with provider eligibility and terms; no bundled/shared key.
Engineering defaults: namespace/applicationId com.gexor.runtime, version 1.0.0-alpha.1/code 1. See technical specification. P0 build verification pending.
