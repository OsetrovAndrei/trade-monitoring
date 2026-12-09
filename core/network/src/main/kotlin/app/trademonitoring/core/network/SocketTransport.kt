package app.trademonitoring.core.network

/** The WebSocket plumbing behind [MarketSocket], so the reconnect logic can be tested without a network. */
interface SocketTransport {
    /** Starts connecting and returns at once. Everything that follows is reported to [listener]. */
    fun connect(url: String, headers: Map<String, String>, listener: SocketListener): SocketConnection
}

interface SocketConnection {
    /** False when the message could not be queued (the socket is closing or closed). */
    fun send(text: String): Boolean

    fun close()
}

/** Callbacks come from the transport's own thread. [onClosed] is called once, for a clean close or a failure. */
interface SocketListener {
    fun onOpen()
    fun onMessage(text: String)
    fun onClosed(cause: Throwable?)
}
