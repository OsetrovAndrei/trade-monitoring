package app.trademonitoring.core.designsystem.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import app.trademonitoring.core.designsystem.theme.TmRadius
import app.trademonitoring.core.designsystem.theme.TmSpacing
import app.trademonitoring.core.designsystem.theme.TmTheme

/** A modal bottom sheet in the Aurora style: translucent sheet fill over the scrim, 28 dp top corners, a grabber. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TmBottomSheet(
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    val surface = TmTheme.colors.surface
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        modifier = modifier,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        shape = RoundedCornerShape(topStart = TmRadius.sheetTop, topEnd = TmRadius.sheetTop),
        containerColor = surface.sheet,
        scrimColor = surface.scrim,
        dragHandle = {
            Box(
                Modifier
                    .padding(vertical = TmSpacing.lg)
                    .size(width = 36.dp, height = 4.dp)
                    .clip(RoundedCornerShape(TmRadius.round))
                    .background(surface.grabber),
            )
        },
        content = content,
    )
}
