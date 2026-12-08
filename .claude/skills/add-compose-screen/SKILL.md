---
name: add-compose-screen
description: Build a Compose screen in the Aurora liquid-glass dark style with UDF state, previews and RU/EN/UK strings.
---
1. State: one immutable `UiState` exposed as `StateFlow`; user actions as a sealed `Event` handled in the ViewModel; one-off effects via a channel only when necessary.
2. Screen composable is stateless (`state`, `onEvent`); `Route` composable collects state with lifecycle awareness.
3. Use design-system components only: glass surfaces (`GlassCard` and friends), Aurora gradient background, theme tokens. Real blur only on API 31+; on API 28-30 use the translucent fill fallback. Do not hardcode colors, so future themes can switch.
4. Charts grid: 1/2/3/4/6/9 slots and 1+N layouts; each slot lets the user swap the instrument; slots must survive rotation and process death.
5. Add `@Preview` for loading, content, empty and error states; check contrast on dark glass.
6. All text from string resources in ru/en/uk; content descriptions for accessibility; touch targets at least 48dp.
