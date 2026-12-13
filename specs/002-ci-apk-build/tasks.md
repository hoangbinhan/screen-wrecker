# Tasks: Automatic APK Build

- [x] T001 Write `.github/workflows/android.yml` (push/PR/dispatch triggers, JDK 21, Gradle cache)
- [x] T002 Run unit tests and `assembleDebug`
- [x] T003 Upload debug APK artifact (30 days) and test reports on failure
- [x] T004 Make the wrapper script executable in git (`chmod +x gradlew`)
- [x] T005 Confirm the first run is green and the artifact exists
