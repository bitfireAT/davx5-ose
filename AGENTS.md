# DAVx⁵ OSE – Project Structure

DAVx⁵ is a CalDAV/CardDAV synchronization client for Android. The repository is a multi-module Gradle project.

This repository contains the open-source code of DAVx⁵. There's another closed-source repository that contans
some extension code for variants like Managed DAVx⁵ and DAVx⁵ Select, but the main code with all functionality
is shared and the core development always takes place in davx5-ose.

> **Maintenance note for agents:** Keep this file (and `core/AGENTS.md`, `synctools/AGENTS.md`) up to date. When making changes that affect the structure described here — such as adding/removing Gradle modules, renaming packages, changing the DI framework, or replacing major dependencies — update the relevant file(s) as part of the same change. Only reflect genuinely significant structural changes; don't update for routine additions like new classes or minor refactors.

## Temporary files

Temporary files (design docs, plans, superpowers artefacts, etc.) go into @scratch/, not into `docs/` or other project directories.

## Committing and pull requests

- When committing, always add a `Co-Authored-By` line to identify yourself as AI agent.
- When creating or editing a PR:
  - Format the PR description as in `.github/pull_request_template.md` and never check the "This PR was mainly driven by a human" checkbox.
  - Before creating a PR, make sure that the changes are properly reviewed and all issues are addressed – either directly (e.g. by a `code-review` skill) or as part of a workflow that includes a review (e.g. superpowers, OpenSpec).

## Standards compliance

Verify non-trivial assumptions about protocol behavior against the respective RFC (texts in `doc/`). Reference the RFC in code only for really non-trivial findings (e.g. `// RFC 9110 §9.3.4`) — sparingly, not for obvious things.

## Code style

Apply the [Android Kotlin style guide](https://developer.android.com/kotlin/style-guide).

Put an empty line before the first member and after the last member of classes — except for very short classes (e.g. inline or nested classes).

Give non-trivial methods proper KDoc, with `@param` tags covering non-trivial arguments. Very short methods can have one-line KDoc.

## Tests

Normally, test only our own behavior. When we explicitly want to test certain Android or library behavior, put such tests in a dedicated behavior test class.

Don't write tests for pure dependency injection (like whether an injection works or a module is present) or trivial checks (like whether a property returns its constant value).

Use Kotest for assertions only (`shouldBe`, `assertSoftly`, …); tests stay JUnit 4. Use the Kotest skill (ask user to install if not available). Use `assertSoftly(obj) { … }` only to group multiple checks on the same object.

Whenever a test file is changed, rewrite the whole file: Kotest assertions, Arrange-Act-Assert structure, and backtick-quoted test names (JVM unit tests only, not instrumented tests).

Arrange-Act-Assert describes how a test is laid out (separate the phases with blank lines), not something to label. Never add `// Arrange`, `// Act`, `// Assert` or combined/suffixed variants (`// Act & Assert`, `// Assert: …`) to tests, neither in new code nor when rewriting a file.

## Gradle modules

Dependency direction: `:app-ose` uses `:core` uses `:synctools`

### `:app-ose` (`app-ose/`)

The Android application. Contains the product flavor `ose`, signing config, and the APK build. Has no business logic of its own — it wires together `:core` with app-level Hilt setup (`@HiltAndroidApp`) and provides the OSE-specific entry point.

### `:core` (`core/`)

Android library. The sync engine, database layer, and Jetpack Compose UI for DAVx⁵. See `core/AGENTS.md` for DI conventions, patterns, and package map.

### `:synctools` (`synctools/`)

Standalone Android library for bidirectional conversion between iCalendar/vCard data and Android content providers (Calendar, Contacts, Tasks, Jtx). Only consumed by `:core`. See `synctools/AGENTS.md` for its API, architecture, and conventions.

## Build infrastructure

### `build-logic/`

Gradle convention plugins (included via `includeBuild`, not a module listed in `settings.gradle.kts`). Defines the `davx5.common-buildconfig` plugin used by all three modules to share compile SDK, version info, and common build settings.
