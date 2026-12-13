# Feature Specification: Automatic APK Build

**Feature Branch**: `002-ci-apk-build` (work lands on `master`)

**Created**: 2026-12-13

**Status**: Approved for implementation

**Input**: The owner tests the finished app as an end user. The cloud workspace that writes the code
has no Android SDK, so every push must be built and tested somewhere that does, and the owner needs
an APK he can install without setting anything up.

## User Scenarios & Testing *(mandatory)*

### User Story 1 - Get an installable APK from every push (Priority: P1)

On every push to `master` (and on demand), GitHub Actions runs the unit tests, builds a debug APK and
publishes it as a downloadable artifact named `screen-wrecker-debug-apk`.

**Independent Test**: Push a commit; the "Android build" workflow turns green and the run page offers
the APK artifact.

**Acceptance Scenarios**:

1. **Given** a push to `master`, **When** the workflow runs, **Then** unit tests run and a debug APK
   is uploaded as an artifact.
2. **Given** a compile error or failing test, **When** the workflow runs, **Then** it fails and the
   failing step is visible on the run page.
3. **Given** the Actions tab, **When** the owner presses "Run workflow", **Then** a build runs on
   demand.

### Edge Cases

- Gradle and SDK downloads are cached between runs to keep builds fast.
- The debug APK is signed with the runner's debug key; installing a later build over it may need an
  uninstall first if the key changes.

## Requirements *(mandatory)*

- **FR-001**: Workflow `.github/workflows/android.yml` MUST run on push to `master`, on pull
  requests and on `workflow_dispatch`.
- **FR-002**: It MUST run `testDebugUnitTest` and `assembleDebug`.
- **FR-003**: It MUST upload `app/build/outputs/apk/debug/*.apk` as an artifact kept 30 days.
- **FR-004**: It MUST upload unit-test reports when tests fail.

## Success Criteria *(mandatory)*

- **SC-001**: A clean push produces a green run with an APK artifact.
- **SC-002**: A typical run finishes in under 10 minutes.

## Assumptions

- GitHub-hosted `ubuntu-latest` runners include the Android SDK command-line tools with licenses
  accepted, so AGP can fetch the compile SDK platform it needs.
- Release signing and Play upload are out of scope.
