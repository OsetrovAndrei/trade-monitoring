package app.trademonitoring.core.network

class FakeTransport : SocketTransport {
    class Attempt(val url: String, val headers: Map<String, String>, val listener: SocketListener) : SocketConnection {
        val sent = mutableListOf<String>()
        var closed = false

        override fun send(text: String): Boolean {
            if (closed) return false
            sent += text
            return true
        }

        override fun close() {
            closed = true
        }
    }

    val attempts = mutableListOf<Attempt>()

    override fun connect(url: String, headers: Map<String, String>, listener: SocketListener): SocketConnection =
        Attempt(url, headers, listener).also { attempts += it }
}
