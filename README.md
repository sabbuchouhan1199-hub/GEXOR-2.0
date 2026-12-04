# GEXOR 2.0

Native Android offline AI runtime. See [project documentation](docs/README.md).

Build with Java 17 and Android SDK 36:

```sh
bash .github/scripts/bootstrap-wrapper.sh
./gradlew :app:assembleDebug :app:testDebugUnitTest :app:lintDebug
```

GitHub Actions performs signed release validation. Keep the original device signing key backed up securely; do not replace it or commit secrets.
