# GEXOR 2.0

Native Android offline AI runtime. Active V1 foundation and future UI/UX changes.
See [current documentation](docs/README.md) and [release policy](docs/v1-docs/08-VERSIONING-AND-RELEASE-GATES.md).
The original platform architecture is retained in [gexor-docs](https://github.com/sabbuchouhan1199-hub/gexor-docs); private reports are separate.

Build with Java 17 and Android SDK 36:

```sh
bash .github/scripts/bootstrap-wrapper.sh
./gradlew :app:assembleDebug :app:testDebugUnitTest :app:lintDebug
```

GitHub Actions performs signed release validation. Do not commit secrets, device reports or signing material. [Security policy](SECURITY.md).

**Accepted foundation:** [GEXOR 1.0.1 / build 123](https://github.com/sabbuchouhan1199-hub/GEXOR-2.0/releases/tag/build-123). [Verification and handoff](docs/v1-docs/09-FOUNDATION-ACCEPTANCE-AND-HANDOFF.md). Next milestone 1.0.2.
