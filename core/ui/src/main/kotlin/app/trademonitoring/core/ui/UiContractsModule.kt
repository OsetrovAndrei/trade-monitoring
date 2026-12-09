package app.trademonitoring.core.ui

import dagger.BindsOptionalOf
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import dagger.multibindings.Multibinds

/** Declares the cross-feature contracts, so the Hilt graph compiles before any feature implements them. */
@Module
@InstallIn(SingletonComponent::class)
abstract class UiContractsModule {
    @BindsOptionalOf
    abstract fun slotContent(): SlotContent

    @BindsOptionalOf
    abstract fun instrumentPicker(): InstrumentPicker

    @Multibinds
    abstract fun chartOverlays(): Set<@JvmSuppressWildcards ChartOverlay>
}
