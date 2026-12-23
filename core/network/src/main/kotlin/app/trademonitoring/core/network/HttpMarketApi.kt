package app.trademonitoring.core.network

import app.trademonitoring.contract.ApiError
import app.trademonitoring.contract.ApiPaths
import app.trademonitoring.contract.CandleHistoryResponse
import app.trademonitoring.contract.ContractJson
import app.trademonitoring.contract.InstrumentSearchResponse
import app.trademonitoring.contract.NewsFeedResponse
import app.trademonitoring.core.common.AppDispatchers
import app.trademonitoring.core.common.Result
import app.trademonitoring.core.common.resultOf
import app.trademonitoring.core.domain.settings.AppSettings
import app.trademonitoring.core.domain.settings.SettingsRepository
import app.trademonitoring.core.model.Symbol
import app.trademonitoring.core.model.Timeframe
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.serialization.KSerializer
import okhttp3.Call
import okhttp3.Callback
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import java.io.IOException
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

class HttpMarketApi(
    private val client: OkHttpClient,
    private val settings: SettingsRepository,
    private val dispatchers: AppDispatchers,
) : MarketApi {

    override suspend fun candles(symbol: Symbol, timeframe: Timeframe, beforeMs: Long?, limit: Int?) =
        get(
            ApiPaths.corePath(ApiPaths.CANDLES),
            CandleHistoryResponse.serializer(),
            ApiPaths.Query.SYMBOL to symbol.value,
            ApiPaths.Query.TIMEFRAME to timeframe.code,
            ApiPaths.Query.BEFORE_MS to beforeMs?.toString(),
            ApiPaths.Query.LIMIT to limit?.toString(),
        )

    override suspend fun searchInstruments(query: String, limit: Int?) =
        get(
            ApiPaths.marketPath(ApiPaths.INSTRUMENT_SEARCH),
            InstrumentSearchResponse.serializer(),
            ApiPaths.Query.Q to query,
            ApiPaths.Query.LIMIT to limit?.toString(),
            sendRussianFlag = true,
        )

    override suspend fun instruments(symbols: List<Symbol>) =
        get(
            ApiPaths.marketPath(ApiPaths.INSTRUMENTS),
            InstrumentSearchResponse.serializer(),
            ApiPaths.Query.SYMBOLS to symbols.takeIf { it.isNotEmpty() }?.joinToString(",") { it.value },
            sendRussianFlag = true,
        )

    override suspend fun news(
        symbols: List<Symbol>,
        sources: List<String>,
        languages: List<String>,
        beforeMs: Long?,
        limit: Int?,
    ) = get(
        ApiPaths.workersPath(ApiPaths.NEWS),
        NewsFeedResponse.serializer(),
        ApiPaths.Query.SYMBOLS to symbols.takeIf { it.isNotEmpty() }?.joinToString(",") { it.value },
        ApiPaths.Query.SOURCES to sources.takeIf { it.isNotEmpty() }?.joinToString(","),
        ApiPaths.Query.LANGUAGES to languages.takeIf { it.isNotEmpty() }?.joinToString(","),
        ApiPaths.Query.BEFORE_MS to beforeMs?.toString(),
        ApiPaths.Query.LIMIT to limit?.toString(),
        sendRussianFlag = true,
    )

    private suspend fun <T> get(
        path: String,
        serializer: KSerializer<T>,
        vararg query: Pair<String, String?>,
        sendRussianFlag: Boolean = false,
    ): Result<T> = resultOf {
        val current = settings.settings.first()
        val request = buildRequest(current, path, query.toList(), sendRussianFlag)
        // The body is read from the socket: never on the caller's thread, which is the main one for a ViewModel.
        withContext(dispatchers.io) {
            client.newCall(request).await().use { response ->
                val body = response.body.string()
                if (!response.isSuccessful) throw response.toException(body)
                ContractJson.decodeFromString(serializer, body)
            }
        }
    }

    private fun buildRequest(
        settings: AppSettings,
        path: String,
        query: List<Pair<String, String?>>,
        sendRussianFlag: Boolean,
    ): Request {
        val base = (settings.serverUrl + path).toHttpUrlOrNull()
            ?: throw IOException("Invalid server address: ${settings.serverUrl}")
        val url = base.newBuilder().apply {
            query.forEach { (name, value) -> if (value != null) addQueryParameter(name, value) }
            if (sendRussianFlag) {
                addQueryParameter(ApiPaths.Query.SHOW_RU, settings.showRussianContent.toString())
            }
        }.build()
        return Request.Builder().url(url).get().apply {
            if (settings.accessToken.isNotEmpty()) header("Authorization", "Bearer ${settings.accessToken}")
        }.build()
    }

    private fun Response.toException(body: String): ApiException {
        val error = runCatching { ContractJson.decodeFromString(ApiError.serializer(), body) }.getOrNull()
        return ApiException(code, error?.code ?: "http_$code", error?.message ?: message.ifEmpty { "HTTP error" })
    }
}

/** Runs the call without blocking and cancels it when the coroutine is cancelled. */
internal suspend fun Call.await(): Response = suspendCancellableCoroutine { cont ->
    cont.invokeOnCancellation { cancel() }
    enqueue(object : Callback {
        override fun onResponse(call: Call, response: Response) = cont.resume(response)
        override fun onFailure(call: Call, e: IOException) = cont.resumeWithException(e)
    })
}
