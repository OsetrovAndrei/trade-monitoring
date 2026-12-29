# Aurora design tokens (variant A, liquid glass dark)

Stream 0.3 of the roadmap. These tokens come from the project design canvas (screens `Main` for the desktop grid and `MobileApp` for Android; the link is in project memory). `aurora-tokens.json` next to this file is the machine-readable copy. Stream 1.2 (`core:designsystem`) turns it into Compose code; nothing here is code yet.

If the canvas and these files disagree, the canvas wins and this folder is updated.

## Rules for consumers
- Only `core:designsystem` may contain color literals. Everything else reads tokens through the theme (`MaterialTheme`-style CompositionLocal), so a second theme can replace the whole set.
- Tokens are semantic roles (`text.secondary`, `market.up`), never "white at 62%" in a screen.
- Themes are one `ThemeTokens` object each. `aurora` is the only complete theme. `dock` and `focus` only have an accent swatch on the canvas, so they stay stubs until designed. The theme setting lists them as "soon".
- Prices use tabular figures everywhere (`font-variant-numeric: tabular-nums`, in Compose `fontFeatureSettings = "tnum"`).
- Up/down colors must also be told apart by sign (`+1,2%` / `−1,2%`), not by color alone.

## Colors (`themes.aurora.color`)
| Role | Value | Use |
| --- | --- | --- |
| `background` | `#04060b` | Screen base. Three radial glows sit over it: teal `#2ee2c4` (top left, alpha .26), blue `#3d7bff` (right, .28), coral `#ff785a` (bottom, .18) |
| `text.primary` / `secondary` / `tertiary` | `#e8eef7` at 100 / 62 / 50 % | Body, labels, hints |
| `accent.base` | `#5ee6c8` | Selected slot ring, chart line, focus ring, logo |
| `accent.text` | `#8ff0d9` | Accent text on dark (tags, "selected" marks) |
| `accent.container` | accent at 12 % | Tag and picked-row fill |
| `accent.switchOn` | `#2fbf9f` | Switch track when on |
| `market.up` / `down` / `neutral` | `#3ddc97` / `#ff5d73` / `#8b97a8` | Price change, candles, news tone dot |
| `chart.*` | line `#5ee6c8`, area gradient 35 % to 0 %, grid white 6 % | Line charts. Volume bars use `market.upFill` / `downFill` (22 %) |
| `chart.ma` / `ema` / `rsi` | `#ffb547` / `#6aa8ff` / `#c9a7ff` | Indicator lines (MA 10, EMA 21, RSI 14). MACD line `chart.macd` `#6aa8ff`, signal `chart.macdSignal` `#ffb547`, histogram `market.upFill` / `downFill` |
| `chart.rsiBand` / `level` | RSI at 6 % / white 16 % | RSI 30–70 band; dashed level lines in indicator panes (RSI 30/70, MACD 0) |
| `surface.*` | white or black at low alpha, see JSON | Hover, selected chip, card, inset track, input, divider, scrim, sheet |

Accent alternatives shown on the canvas (a future user setting): `#5ee6c8`, `#6aa8ff`, `#ffb547`, `#ff7a8a`.

## Glass (`themes.aurora.glass`)
A glass surface is: a 160° gradient fill (white 10 % → 2.5 % at 45 % → 5 %), a 1 dp border (white 13 %), an inner top highlight (white 22 %) and bottom edge (white 5 %), a drop shadow (black 45 %, blur 44, y 18), and, where the platform allows, the backdrop with saturation ×1.7. The canvas also blurs the backdrop by 24 dp; the backdrop is only smooth glows, where that blur cannot be seen, so the app leaves it out.

| API | Rendering |
| --- | --- |
| 31+ | The background behind the surface, painted once with the saturation into a small picture that every surface shares. No blur pass: a live one kept the charts at about 37 frames a second on a Redmi 9 |
| 28–30 | **Translucent fill fallback**: no blur, gradient `rgba(40,48,64,.92)` → `rgba(18,22,32,.94)`, same border, highlight and shadow |
| any | The "Less effects" switch in Settings forces the fallback. It is on by itself below API 31 and can be turned on above it |

Sheets and dialogs sit on top of glass: sheet fill `rgba(16,20,30,.97)` (dialog `.72`) over a scrim `rgba(2,4,8,.5)`. A sheet is its own window and gets no backdrop blur, so the fill alone has to keep its text readable.

## Typography (`typography`)
- Body: **Inter** 400/500/600/700. Display (titles): **Space Grotesk** 500/600/700.
- Space Grotesk has no Cyrillic glyphs, and the UI is Russian by default. Titles in `ru` and `uk` therefore fall back to Inter SemiBold (`displayFallbackForCyrillic`). Do not rely on the display family being drawn in Russian text. Check the real result on the tablet before polishing.
- Both fonts are OFL. Bundle them in `core:designsystem` (`res/font`); the canvas loads them from Google Fonts, the app must not.
- Scale (sp): screen title 19, sheet title 18, dialog title 17, panel title 15, body 14, news title 14.5, label 13, symbol 13.5 bold, caption 12, micro 11. Line height 1.4 for running text.

## Spacing, radii, sizes
- Spacing (dp): 2, 4, 6, 8, 12, 16, 20. Screen padding 12, chart grid gap 10.
- Radii (dp): tag 6, control 10, segmented 12, input 14, card 18, panel 20, dialog 22, bottom bar 24, sheet top 28, `round` 999 (pills and dots). Title letter spacing is -0.01 em.
- Touch targets are at least 48 dp tall (rows 56 dp). The bottom navigation bar floats 16 dp above the edge and is 68 dp high.
- Switch: track 46×28, knob 22 (small switch 40×24, knob 18).

## Out of scope here
Icons, motion, light themes and the component list (`GlassCard`, bars, chips, sheets, rows). Stream 1.2 owns components and previews, and the "Less effects" switch lives in the 2.4 settings screen on top of the 1.2 glass fallback.
