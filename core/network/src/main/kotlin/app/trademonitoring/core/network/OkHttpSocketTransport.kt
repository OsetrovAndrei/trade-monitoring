package app.trademonitoring.core.network

import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener

class OkHttpSocketTransport(private val client: OkHttpClient) : SocketTransport {
    override fun connect(url: String, headers: Map<String, String>, listener: SocketListener): SocketConnection {
        val request = Request.Builder().url(url).apply { headers.forEach { (k, v) -> header(k, v) } }.build()
        val socket = client.newWebSocket(
            request,
            object : WebSocketListener() {
                override fun onOpen(webSocket: WebSocket, response: Response) = listener.onOpen()
                override fun onMessage(webSocket: WebSocket, text: String) = listener.onMessage(text)
                override fun onClosing(webSocket: WebSocket, code: Int, reason: String) {
                    webSocket.close(code, reason)
                }
                override fun onClosed(webSocket: WebSocket, code: Int, reason: String) = listener.onClosed(null)
                override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) = listener.onClosed(t)
            },
        )
        return object : SocketConnection {
            override fun send(text: String) = socket.send(text)
            override fun close() {
                socket.close(1000, null)
            }
        }
    }
}
