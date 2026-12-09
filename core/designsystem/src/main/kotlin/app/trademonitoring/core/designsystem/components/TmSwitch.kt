package app.trademonitoring.core.designsystem.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.tooling.preview.Preview
import app.trademonitoring.core.designsystem.theme.TmSize
import app.trademonitoring.core.designsystem.theme.TmSpacing
import app.trademonitoring.core.designsystem.theme.TmTheme

/** The switch from the design: track 46x28, knob 22 (small: 40x24, knob 18). */
@Composable
fun TmSwitch(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    small: Boolean = false,
    enabled: Boolean = true,
) {
    val colors = TmTheme.colors
    val trackWidth = if (small) TmSize.smallSwitchTrackWidth else TmSize.switchTrackWidth
    val trackHeight = if (small) TmSize.smallSwitchTrackHeight else TmSize.switchTrackHeight
    val knob = if (small) TmSize.smallSwitchKnob else TmSize.switchKnob
    val inset = (trackHeight - knob) / 2
    val track by animateColorAsState(if (checked) colors.accent.switchOn else colors.surface.switchOff, label = "track")
    val knobX by animateDpAsState(if (checked) trackWidth - knob - inset else inset, label = "knob")
    Box(
        modifier
            .minimumInteractiveComponentSize()
            .toggleable(value = checked, enabled = enabled, role = Role.Switch, onValueChange = onCheckedChange),
        contentAlignment = Alignment.Center,
    ) {
        Box(Modifier.size(trackWidth, trackHeight).clip(CircleShape).background(track)) {
            Box(
                Modifier
                    .offset(x = knobX, y = inset)
                    .size(knob)
                    .clip(CircleShape)
                    .background(colors.surface.switchKnob),
            )
        }
    }
}

@Preview
@Composable
private fun SwitchPreview() = PreviewSurface {
    Row(horizontalArrangement = Arrangement.spacedBy(TmSpacing.lg)) {
        TmSwitch(checked = true, onCheckedChange = {})
        TmSwitch(checked = false, onCheckedChange = {})
        TmSwitch(checked = true, onCheckedChange = {}, small = true)
    }
}
