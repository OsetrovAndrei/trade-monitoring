package app.trademonitoring.core.network

import app.trademonitoring.core.common.AppDispatchers
import app.trademonitoring.core.domain.settings.SettingsRepository
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import okhttp3.OkHttpClient
import java.util.concurrent.TimeUnit
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object NetworkModule {
    @Provides
    @Singleton
    fun okHttpClient(): OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .build()

    @Provides
    @Singleton
    fun marketApi(client: OkHttpClient, settings: SettingsRepository, dispatchers: AppDispatchers): MarketApi =
        HttpMarketApi(client, settings, dispatchers)

    @Provides
    @Singleton
    fun serverProbe(client: OkHttpClient, settings: SettingsRepository, dispatchers: AppDispatchers): ServerProbe =
        HttpServerProbe(client, settings, dispatchers)

    @Provides
    @Singleton
    fun marketSocket(client: OkHttpClient, settings: SettingsRepository, dispatchers: AppDispatchers): MarketSocket =
        MarketSocket(
            transport = OkHttpSocketTransport(client),
            settings = settings,
            scope = CoroutineScope(SupervisorJob() + dispatchers.io),
        )

    @Provides
    fun liveMarket(socket: MarketSocket): LiveMarket = socket
}
