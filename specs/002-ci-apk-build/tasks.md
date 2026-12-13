# Tasks: Automatic APK Build

- [ ] T001 Write `.github/workflows/android.yml` (push/PR/dispatch triggers, JDK 21, Gradle cache)
- [ ] T002 Run unit tests and `assembleDebug`
- [ ] T003 Upload debug APK artifact (30 days) and test reports on failure
- [ ] T004 Make the wrapper script executable in git (`chmod +x gradlew`)
- [ ] T005 Confirm the first run is green and the artifact exists
