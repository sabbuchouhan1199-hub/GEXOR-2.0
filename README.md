# GEXOR 2.0

Native Android chat app with live Gemini and an offline demo.
See [current documentation](docs/README.md) and [release policy](docs/v1-docs/08-VERSIONING-AND-RELEASE-GATES.md).
The original platform architecture is retained in [gexor-docs](https://github.com/sabbuchouhan1199-hub/gexor-docs); private reports are separate.

Build with Gradle 9.9.3, AGP 9.5.1, Kotlin/Compose compiler 2.4.20, JDK 17, Android SDK 37.2 (`platforms;android-37.2`) and build-tools 37.0.0. Target API 37; minimum API 26. CI and APK signing use the same SDK tools:

```sh
sdkmanager "platforms;android-37.2" "build-tools;37.0.0"
```

```sh
bash .github/scripts/bootstrap-wrapper.sh
./gradlew :app:assembleDebug :app:testDebugUnitTest :app:lintDebug
```

GitHub Actions performs signed release validation. Do not commit secrets, device reports or signing material. [Security policy](SECURITY.md).

**Accepted personal release** · [V1.0.3 build 141](https://github.com/sabbuchouhan1199-hub/GEXOR-2.0/releases/tag/build-141). [Device verification and acceptance](docs/v1-docs/15-V1.0.3-LIVE-GEMINI.md).
