package app.trademonitoring.core.network

import app.trademonitoring.contract.ApiPaths
import app.trademonitoring.core.common.AppDispatchers
import app.trademonitoring.core.domain.settings.SettingsRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.IOException
import java.util.concurrent.TimeUnit

/** What the "check connection" button of the settings learns about the server. */
sealed interface ProbeResult {
    data class Reachable(val latencyMs: Long) : ProbeResult

    /** Something answered at the address, but not with success. */
    data class HttpError(val status: Int) : ProbeResult

    data object Unreachable : ProbeResult
}

/** Asks the server of the saved settings whether it is there. */
fun interface ServerProbe {
    suspend fun check(): ProbeResult
}

/** `GET /market/health` with the saved token: the route the dev proxy and the deploy give the market service. */
class HttpServerProbe(
    client: OkHttpClient,
    private val settings: SettingsRepository,
    private val dispatchers: AppDispatchers,
) : ServerProbe {
    // A person is waiting: give up sooner than a data request would.
    private val client = client.newBuilder().callTimeout(TIMEOUT_SECONDS, TimeUnit.SECONDS).build()

    override suspend fun check(): ProbeResult = withContext(dispatchers.io) {
        val current = settings.settings.first()
        try {
            val request = Request.Builder().url(current.serverUrl + ApiPaths.MARKET + HEALTH).apply {
                if (current.accessToken.isNotEmpty()) header("Authorization", "Bearer ${current.accessToken}")
            }.build()
            val start = System.nanoTime()
            client.newCall(request).await().use { response ->
                if (response.isSuccessful) {
                    ProbeResult.Reachable(TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - start))
                } else {
                    ProbeResult.HttpError(response.code)
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: IOException) {
            ProbeResult.Unreachable
        } catch (e: IllegalArgumentException) {
            // An address or a token that cannot go into a request at all.
            ProbeResult.Unreachable
        }
    }

    private companion object {
        const val HEALTH = "/health"
        const val TIMEOUT_SECONDS = 8L
    }
}
