# 08 — V1 versioning and release gates

Owner direction, 2026-12-04: sanitize all three repositories before moving forward from 1.0.1. All subsequent changes, including UI/UX, remain V1 until the 1.10.10 milestone. V2 requires a separate explicit approval.

- VERSION is the single source of the Android versionName. The first sanitized release uses 1.0.1. Previous builds retain their original recorded version (build 122 was 1.1.0). This deliberate display-version reset does not reset Android versionCode.
- Custom version convention: minor and patch each range from 0 to 10. As a planning default, increment patch through 10, then increment minor and reset patch to 0. Do not promote to 2.0.0 automatically. Owner may approve a different increment within V1.
- Android versionCode and GitHub build-N release tags are independent, strictly increasing for new published releases. The updater compares versionCode, not versionName. Never reuse an already published build number or signing identity.
- Every new release must pass compilation, lint, tests, dependency audit, source hygiene, API 26 and Android 11 emulator checks, same-signature upgrade, retained encrypted credentials and versioned reports.
- Physical device acceptance requires owner confirmation, matching build-labelled diagnostics, and verification of the intended change. A successful CI result alone is insufficient.
- No automatic deletion of older reports or releases. Existing unversioned logs are historical evidence of unknown build.
- Branch protection excluded. Signing backup verification and full historical secret scanning remain owner/administrative tasks.

Repository roles: GEXOR-2.0 is the active native Android implementation and requirement authority; gexor-docs is the preserved long-term architecture reference; GEXOR-CGDS is private diagnostics evidence only.

## Baseline closure
Build 123 (1.0.1) was published and matching physical-device reports received on 2026-12-04. See [09](09-FOUNDATION-ACCEPTANCE-AND-HANDOFF.md). Next planned milestone 1.0.2, with scope approval before code changes. V2 remains deferred.

Build 148 (1.0.4) supersedes build 141 as the accepted personal baseline on 2026-12-05. CI, owner physical checklist and matching private diagnostic evidence are recorded in [16](16-V1.0.4-LOCAL-HISTORY.md). No subsequent version scope approved by this closure.
