package app.trademonitoring.core.database

import android.content.Context
import androidx.room.Room
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object DatabaseModule {
    @Provides
    @Singleton
    fun database(@ApplicationContext context: Context): TmDatabase =
        Room.databaseBuilder(context, TmDatabase::class.java, "trademonitoring.db").build()

    @Provides
    fun workspaceDao(db: TmDatabase): WorkspaceDao = db.workspaceDao()

    @Provides
    fun watchlistDao(db: TmDatabase): WatchlistDao = db.watchlistDao()

    @Provides
    fun candleDao(db: TmDatabase): CandleDao = db.candleDao()
}
