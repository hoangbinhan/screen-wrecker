# Implementation Plan: Automatic APK Build

**Branch**: `002-ci-apk-build` (on `master`) | **Date**: 2026-12-13 | **Spec**: [spec.md](./spec.md)

## Summary

One GitHub Actions workflow: checkout → JDK 21 (Temurin) → `gradle/actions/setup-gradle` (cache) →
`./gradlew testDebugUnitTest assembleDebug` → upload APK artifact (and test reports on failure).

## Technical Context

**Language/Version**: GitHub Actions YAML; Gradle wrapper from the repo

**Primary Dependencies**: `actions/checkout@v4`, `actions/setup-java@v4`,
`gradle/actions/setup-gradle@v4`, `actions/upload-artifact@v4`

**Target Platform**: `ubuntu-latest` hosted runner

## Constitution Check

- I. Spec before code: this folder.
- Workflow section of the constitution: every push builds; red builds get fixed first. ✅

## Project Structure

```text
.github/workflows/android.yml
```
