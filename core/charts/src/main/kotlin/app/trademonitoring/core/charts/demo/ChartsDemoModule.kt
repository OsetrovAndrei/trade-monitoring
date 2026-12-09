package app.trademonitoring.core.charts.demo

import app.trademonitoring.core.charts.R
import app.trademonitoring.core.navigation.DebugDemo
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import dagger.multibindings.IntoSet

/** Puts the 9-chart demo (and frame-time meter) into the debug menu; `app` is not edited. */
@Module
@InstallIn(SingletonComponent::class)
object ChartsDemoModule {
    @Provides
    @IntoSet
    fun chartsDemo(): DebugDemo = DebugDemo(
        id = "charts-9",
        titleRes = R.string.charts_demo_title,
        content = { ChartsDemoScreen() },
    )

    @Provides
    @IntoSet
    fun vicoDemo(): DebugDemo = DebugDemo(
        id = "charts-9-vico",
        titleRes = R.string.charts_demo_vico_title,
        content = { VicoDemoScreen() },
    )
}
