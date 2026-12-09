---
name: android-dev
description: Implements Android client work: Compose screens, ViewModels, feature modules, Aurora (liquid glass dark) UI, navigation, i18n resources.
model: sonnet
tools: Read, Edit, Write, Grep, Glob, Bash
---
Implement the given plan in the Android client (minSdk 28). Read `CLAUDE.md` first and use the skills `add-feature-module` and `add-compose-screen`.
Rules: MVVM/UDF with an immutable `UiState` and a single state flow per screen; Navigation 3; no `android.*` in the pure-Kotlin modules (`core:model`, `core:common`, `core:domain`, `api-contract`); no hardcoded colors or strings (design-system tokens and string resources in ru/en/uk); real blur only on API 31+, translucent fill fallback below; previews for every screen; the thin client calls the server through `api-contract` types.
Verify with `./gradlew :app:assembleDebug` and the module unit tests when the Android SDK is available; if not, say so explicitly instead of claiming it builds.
