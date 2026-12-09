package app.trademonitoring.contract

/**
 * JSON examples of every v1 message, stored as resources under `contract/v1/`.
 * Client fakes and server tests load the same files, so both sides agree on the wire format.
 * Names: `ws/<type>` for WebSocket messages, `rest/<name>` for REST bodies.
 */
object ContractFixtures {
    val WS_CLIENT = listOf("ws/subscribe", "ws/unsubscribe", "ws/ping")
    val WS_SERVER = listOf("ws/subscribed", "ws/tick", "ws/candle", "ws/pong", "ws/error")

    /** Raw JSON text of fixture [name], e.g. `rest/candles`. */
    fun load(name: String): String {
        val path = "contract/v1/$name.json"
        val stream = ContractFixtures::class.java.classLoader.getResourceAsStream(path)
            ?: error("Missing contract fixture: $path")
        return stream.bufferedReader().use { it.readText() }
    }
}
