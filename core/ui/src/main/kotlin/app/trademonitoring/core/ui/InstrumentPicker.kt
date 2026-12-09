package app.trademonitoring.core.ui

import androidx.compose.runtime.Composable
import app.trademonitoring.core.model.Symbol

/**
 * Lets the user choose an instrument. `feature:search` implements it (a bottom sheet with search),
 * `feature:workspace` shows it when a slot swaps its instrument, so the grid never imports search.
 *
 * Bind it with `@Binds` or `@Provides` of a single value; the binding is optional (`@BindsOptionalOf`
 * in [UiContractsModule]) and the consumer hides its "change instrument" action when nothing is bound.
 */
interface InstrumentPicker {
    /**
     * Shows the picker while it is in the composition. The caller removes it from the composition after
     * [onPicked] or [onDismiss]. [current] is the instrument the slot shows now, if any.
     */
    @Composable
    fun Picker(current: Symbol?, onPicked: (Symbol) -> Unit, onDismiss: () -> Unit)
}
