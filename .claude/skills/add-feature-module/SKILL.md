---
name: add-feature-module
description: Create a new Android feature module (feature:charts, feature:watchlist, feature:news, feature:settings) with the project's conventions.
---
1. Module `feature/<name>` with its own `build.gradle.kts`; register in `settings.gradle.kts` inside the Android-only block (guarded by `tm.skipAndroid`).
2. Package `app.trademonitoring.feature.<name>`: `<Name>Route` (entry composable), `<Name>Screen` (stateless), `<Name>ViewModel`, `<Name>UiState` (immutable data class/sealed), `<Name>Event`, navigation key for Navigation 3.
3. Depends only on `core:*` modules and `api-contract`; never on another feature module (navigation between features goes through keys exposed by `app`).
4. Strings in `res/values` (ru, default), `values-en`, `values-uk`. No colors or dimensions outside design-system tokens.
5. ViewModel tests with fake repositories; add a Konsist rule if a new boundary appears. Wire into `app` last.
