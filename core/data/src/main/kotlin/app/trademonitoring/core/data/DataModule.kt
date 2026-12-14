package app.trademonitoring.core.data

import app.trademonitoring.core.common.AppDispatchers
import app.trademonitoring.core.common.DefaultAppDispatchers
import app.trademonitoring.core.database.CandleDao
import app.trademonitoring.core.database.WatchlistDao
import app.trademonitoring.core.database.WorkspaceDao
import app.trademonitoring.core.domain.watchlist.WatchlistRepository
import app.trademonitoring.core.domain.workspace.WorkspaceRepository
import app.trademonitoring.core.network.LiveMarket
import app.trademonitoring.core.network.MarketApi
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object DataModule {
    @Provides
    @Singleton
    fun dispatchers(): AppDispatchers = DefaultAppDispatchers

    @Provides
    @Singleton
    fun workspaceRepository(dao: WorkspaceDao, dispatchers: AppDispatchers): WorkspaceRepository =
        RoomWorkspaceRepository(dao, dispatchers)

    @Provides
    @Singleton
    fun watchlistRepository(dao: WatchlistDao, dispatchers: AppDispatchers): WatchlistRepository =
        RoomWatchlistRepository(dao, dispatchers)

    @Provides
    @Singleton
    fun candleRepository(dao: CandleDao, api: MarketApi, liveMarket: LiveMarket, dispatchers: AppDispatchers): CandleRepository =
        RoomCandleRepository(dao, api, liveMarket, dispatchers)
}
