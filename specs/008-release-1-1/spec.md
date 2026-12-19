# Spec 008: Release 1.1 version bump

**Status**: Done · **Date**: 2026-12-19 · **Asked by**: Hoang ("bump cho tôi version mới ở trên nhánh master đi")

## Why

Version 6 of the app (spec 007: spreading fire, birds, monster, acid, black hole, 19 weapons) is
going to Google Play as an update. Google Play only accepts an upload whose `versionCode` is higher
than the last one, and the store listing shows `versionName` to players.

## Requirements

- **FR-001**: `versionCode` goes from 1 to 2.
- **FR-002**: `versionName` goes from "1" to "1.1", the next minor version, matching the release
  name "1.1 – Fire & Feathers".
- **FR-003**: Nothing else in the app changes. CI "Android build" stays green and the debug APK
  reports the new version.

## Out of scope

- Signing a release bundle (AAB) and uploading it to Play: Hoang does that in Play Console.
