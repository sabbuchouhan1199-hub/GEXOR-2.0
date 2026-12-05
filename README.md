# GEXOR 2.0

Native Android chat app with live Gemini and an offline demo.
See [current documentation](docs/README.md) and [release policy](docs/v1-docs/08-VERSIONING-AND-RELEASE-GATES.md).
The original platform architecture is retained in [gexor-docs](https://github.com/sabbuchouhan1199-hub/gexor-docs); private reports are separate.

Build with Java 17 and Android SDK 36:

```sh
bash .github/scripts/bootstrap-wrapper.sh
./gradlew :app:assembleDebug :app:testDebugUnitTest :app:lintDebug
```

GitHub Actions performs signed release validation. Do not commit secrets, device reports or signing material. [Security policy](SECURITY.md).

**Accepted personal release** · [V1.0.3 build 141](https://github.com/sabbuchouhan1199-hub/GEXOR-2.0/releases/tag/build-141). [Device verification and acceptance](docs/v1-docs/15-V1.0.3-LIVE-GEMINI.md).
