---
name: add-feature-module
description: Build an Android feature module (feature:chart, feature:workspace, feature:search, feature:watchlist, feature:settings, feature:news) with the project's conventions.
---
1. The MVP feature modules already exist (stream 0.1 registers them; see `docs/roadmap.md`). Only a module outside the roadmap is new: create `feature/<name>` with its own `build.gradle.kts` and register it in `settings.gradle.kts` inside the Android-only block (guarded by `tm.skipAndroid`) and add it to `app`'s dependencies, in its own small PR.
2. Package `app.trademonitoring.feature.<name>`: `<Name>Route` (entry composable), `<Name>Screen` (stateless), `<Name>ViewModel`, `<Name>UiState` (immutable data class/sealed), `<Name>Event`. Its Navigation 3 key is already in `core:navigation` (0.1 adds every MVP key; a screen outside the roadmap adds its key there in its own small PR).
3. Depends only on `core:*` modules and `api-contract`; never on another feature module. Features meet through the contracts in `core:ui` (`SlotContent`, `InstrumentPicker`, `ChartOverlay`) and the repositories in `core:data`; navigation between features uses the keys in `core:navigation`.
4. Strings in `res/values` (ru, default), `values-en`, `values-uk`. No colors or dimensions outside design-system tokens.
5. ViewModel tests with the fakes from `core:testing`; add a Konsist rule if a new boundary appears. Contribute the navigation entry, a demo screen for the debug menu and any `core:ui` contract implementation through Hilt from the feature module (`app` depends on it: 0.1 adds the MVP modules, step 1 a new one); never edit `app` otherwise.
