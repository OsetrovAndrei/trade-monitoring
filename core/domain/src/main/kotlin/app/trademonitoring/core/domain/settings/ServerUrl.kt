package app.trademonitoring.core.domain.settings

/**
 * Trims [raw], adds `http://` when no scheme is given, drops trailing slashes and checks the result.
 * Returns null for an empty or malformed address, or a scheme other than http(s).
 */
fun normalizeServerUrl(raw: String): String? {
    val trimmed = raw.trim()
    if (trimmed.isEmpty()) return null
    val withScheme = if ("://" in trimmed) trimmed else "http://$trimmed"
    val match = URL_PATTERN.matchEntire(withScheme) ?: return null
    val scheme = match.groupValues[1].lowercase()
    if (scheme != "http" && scheme != "https") return null
    val port = match.groupValues[3]
    if (port.isNotEmpty() && port.drop(1).toInt() !in 1..65535) return null
    return "$scheme://${match.groupValues[2]}$port${match.groupValues[4].trimEnd('/')}"
}

/**
 * Whether [token] can travel in an HTTP header: visible ASCII only, or empty for a server that needs none.
 * Anything else makes the HTTP client throw while it builds the request.
 */
fun isValidAccessToken(token: String): Boolean = token.all { it in '!'..'~' }

/** The WebSocket address for a normalized REST base URL: `https` becomes `wss`, `http` becomes `ws`. */
fun String.toWebSocketBase(): String = when {
    startsWith("https://") -> "wss://" + removePrefix("https://")
    startsWith("http://") -> "ws://" + removePrefix("http://")
    else -> this
}

private val URL_PATTERN = Regex("^([A-Za-z][A-Za-z0-9+.-]*)://((?:[A-Za-z0-9_-]+\\.)*[A-Za-z0-9_-]+\\.?|\\[[0-9A-Fa-f:]+])(:\\d{1,5})?((?:/[^\\s?#]*)?)$")
