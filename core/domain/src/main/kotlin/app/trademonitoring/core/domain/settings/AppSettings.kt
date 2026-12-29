package app.trademonitoring.core.domain.settings

/**
 * User settings that the whole client reads. The language is not here on purpose: it lives in the
 * per-app locale of the system (0.1). The Russian-content toggle is not the UI language.
 *
 * @property themeId id of the selected theme, `aurora` by default.
 * @property lessEffects the "Less effects" switch: a flat fill instead of glass that shows the background.
 * @property hidePanesInLowSlots hides the RSI and MACD panes in a chart slot too low for them; full screen shows them.
 * @property showRussianContent off by default; only REST requests send it (WS v1 has no such field).
 * @property serverUrl base URL of the one server address (REST and WS both derive from it).
 * @property accessToken token for the server, empty when the server needs none.
 */
data class AppSettings(
    val themeId: String = DEFAULT_THEME_ID,
    val showRussianContent: Boolean = false,
    val serverUrl: String = DEFAULT_SERVER_URL,
    val accessToken: String = "",
    val lessEffects: Boolean = false,
    val hidePanesInLowSlots: Boolean = true,
) {
    companion object {
        const val DEFAULT_THEME_ID = "aurora"

        /** The dev proxy on the host seen from the Android emulator; real devices set their own address. */
        const val DEFAULT_SERVER_URL = "http://10.0.2.2:8080"
    }
}
