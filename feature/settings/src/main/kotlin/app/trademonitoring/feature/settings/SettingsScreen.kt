package app.trademonitoring.feature.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import app.trademonitoring.core.designsystem.components.TmButton
import app.trademonitoring.core.designsystem.components.TmButtonStyle
import app.trademonitoring.core.designsystem.components.TmCard
import app.trademonitoring.core.designsystem.components.TmChip
import app.trademonitoring.core.designsystem.components.TmSwitch
import app.trademonitoring.core.designsystem.components.TmTopBar
import app.trademonitoring.core.designsystem.theme.TmRadius
import app.trademonitoring.core.designsystem.theme.TmSize
import app.trademonitoring.core.designsystem.theme.TmSpacing
import app.trademonitoring.core.designsystem.theme.TmTheme
import app.trademonitoring.core.designsystem.theme.TmThemes
import app.trademonitoring.core.network.ProbeResult

/** A form this wide reads well; on a tablet it is centred instead of stretched. */
private val MaxFormWidth = 640.dp

/** Stateless settings screen: server and access, appearance, language, content. */
@Composable
fun SettingsScreen(
    state: SettingsUiState,
    language: AppLanguage,
    onLanguage: (AppLanguage) -> Unit,
    onEvent: (SettingsEvent) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier.fillMaxSize().imePadding()) {
        TmTopBar(stringResource(R.string.settings_title))
        if (!state.loaded) return@Column
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Column(
                Modifier.widthIn(max = MaxFormWidth).fillMaxWidth().padding(horizontal = TmSize.screenPadding, vertical = TmSpacing.md),
                verticalArrangement = Arrangement.spacedBy(TmSpacing.md),
            ) {
                ServerSection(state, onEvent)
                AppearanceSection(state, onEvent)
                LanguageSection(language, onLanguage)
                Section(R.string.settings_section_content) {
                    SwitchRow(
                        title = stringResource(R.string.settings_russian_content),
                        subtitle = stringResource(R.string.settings_russian_content_hint),
                        checked = state.showRussianContent,
                        onCheckedChange = { onEvent(SettingsEvent.RussianContentChanged(it)) },
                    )
                }
                Text(
                    stringResource(R.string.settings_disclaimer),
                    style = TmTheme.typography.caption,
                    color = TmTheme.colors.text.secondary,
                )
            }
        }
    }
}

@Composable
private fun Section(titleRes: Int, content: @Composable () -> Unit) {
    Text(
        stringResource(titleRes),
        Modifier.padding(top = TmSpacing.md, start = TmSpacing.sm),
        style = TmTheme.typography.label,
        color = TmTheme.colors.text.secondary,
    )
    TmCard(Modifier.fillMaxWidth(), contentPadding = PaddingValues(TmSpacing.lg)) {
        Column(verticalArrangement = Arrangement.spacedBy(TmSpacing.lg)) { content() }
    }
}

@Composable
private fun ServerSection(state: SettingsUiState, onEvent: (SettingsEvent) -> Unit) {
    var showToken by rememberSaveable { mutableStateOf(false) }
    val save = { onEvent(SettingsEvent.SaveAndCheck) }
    Section(R.string.settings_section_server) {
        LabeledField(
            label = stringResource(R.string.settings_server_url),
            value = state.serverUrl,
            onValueChange = { onEvent(SettingsEvent.ServerUrlChanged(it)) },
            keyboardType = KeyboardType.Uri,
            onDone = save,
        )
        LabeledField(
            label = stringResource(R.string.settings_access_token),
            value = state.accessToken,
            onValueChange = { onEvent(SettingsEvent.AccessTokenChanged(it)) },
            keyboardType = KeyboardType.Password,
            onDone = save,
            transformation = if (showToken) VisualTransformation.None else PasswordVisualTransformation(),
            trailing = {
                TmButton(
                    stringResource(if (showToken) R.string.settings_hide_token else R.string.settings_show_token),
                    onClick = { showToken = !showToken },
                    style = TmButtonStyle.Text,
                )
            },
        )
        ConnectionStatus(state.connection)
        TmButton(
            stringResource(R.string.settings_save_and_check),
            onClick = save,
            modifier = Modifier.fillMaxWidth(),
            style = TmButtonStyle.Secondary,
            enabled = state.connection != ConnectionCheck.Checking,
        )
    }
}

@Composable
private fun ConnectionStatus(check: ConnectionCheck) {
    val colors = TmTheme.colors
    val (text, color) = when (check) {
        ConnectionCheck.NotChecked -> return
        ConnectionCheck.Checking -> stringResource(R.string.settings_checking) to colors.text.secondary
        ConnectionCheck.InvalidAddress -> stringResource(R.string.settings_invalid_address) to colors.market.down
        ConnectionCheck.InvalidToken -> stringResource(R.string.settings_invalid_token) to colors.market.down
        is ConnectionCheck.Done -> when (val result = check.result) {
            is ProbeResult.Reachable -> stringResource(R.string.settings_connected, result.latencyMs) to colors.market.up
            is ProbeResult.HttpError -> stringResource(R.string.settings_http_error, result.status) to colors.market.down
            ProbeResult.Unreachable -> stringResource(R.string.settings_unreachable) to colors.market.down
        }
    }
    Text(
        text,
        Modifier.semantics { liveRegion = LiveRegionMode.Polite },
        style = TmTheme.typography.bodyStrong,
        color = color,
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AppearanceSection(state: SettingsUiState, onEvent: (SettingsEvent) -> Unit) {
    Section(R.string.settings_section_appearance) {
        Column {
            Text(stringResource(R.string.settings_theme), style = TmTheme.typography.bodyStrong, color = TmTheme.colors.text.primary)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(TmSpacing.xs)) {
                // A theme that is only planned is listed, but cannot be picked.
                TmThemes.all.forEach { theme ->
                    val name = stringResource(theme.titleRes)
                    TmChip(
                        text = if (theme.available) name else stringResource(R.string.settings_theme_soon, name),
                        selected = theme.id == state.themeId,
                        onClick = { if (theme.available) onEvent(SettingsEvent.ThemeSelected(theme.id)) },
                    )
                }
            }
        }
        SwitchRow(
            title = stringResource(R.string.settings_less_effects),
            subtitle = stringResource(R.string.settings_less_effects_hint),
            checked = state.lessEffects,
            onCheckedChange = { onEvent(SettingsEvent.LessEffectsChanged(it)) },
        )
        SwitchRow(
            title = stringResource(R.string.settings_hide_panes),
            subtitle = stringResource(R.string.settings_hide_panes_hint),
            checked = state.hidePanesInLowSlots,
            onCheckedChange = { onEvent(SettingsEvent.HidePanesInLowSlotsChanged(it)) },
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun LanguageSection(language: AppLanguage, onLanguage: (AppLanguage) -> Unit) {
    Section(R.string.settings_section_language) {
        FlowRow(horizontalArrangement = Arrangement.spacedBy(TmSpacing.xs)) {
            AppLanguage.entries.forEach { option ->
                TmChip(
                    text = stringResource(option.nameRes),
                    selected = option == language,
                    onClick = { if (option != language) onLanguage(option) },
                )
            }
        }
    }
}

/** A title, a hint and a switch; the whole row toggles. */
@Composable
private fun SwitchRow(title: String, subtitle: String, checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    Row(
        Modifier.fillMaxWidth().toggleable(value = checked, role = Role.Switch, onValueChange = onCheckedChange),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(TmSpacing.lg),
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, style = TmTheme.typography.bodyStrong, color = TmTheme.colors.text.primary)
            Text(subtitle, style = TmTheme.typography.caption, color = TmTheme.colors.text.secondary)
        }
        // The row is the one control for TalkBack; the switch only shows the state.
        TmSwitch(checked = checked, onCheckedChange = onCheckedChange, modifier = Modifier.clearAndSetSemantics {})
    }
}

@Composable
private fun LabeledField(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    keyboardType: KeyboardType,
    onDone: () -> Unit,
    transformation: VisualTransformation = VisualTransformation.None,
    trailing: (@Composable () -> Unit)? = null,
) {
    val colors = TmTheme.colors
    val shape = RoundedCornerShape(TmRadius.input)
    Column(verticalArrangement = Arrangement.spacedBy(TmSpacing.xs)) {
        Text(label, style = TmTheme.typography.label, color = colors.text.secondary)
        Row(
            Modifier
                .fillMaxWidth()
                .background(colors.surface.input, shape)
                .border(1.dp, colors.surface.inputBorder, shape)
                .padding(start = TmSpacing.xl, end = TmSpacing.xs),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            BasicTextField(
                value = value,
                onValueChange = onValueChange,
                modifier = Modifier.weight(1f).semantics { contentDescription = label },
                singleLine = true,
                textStyle = TmTheme.typography.body.copy(color = colors.text.primary),
                cursorBrush = SolidColor(colors.accent.base),
                visualTransformation = transformation,
                keyboardOptions = KeyboardOptions(autoCorrectEnabled = false, keyboardType = keyboardType, imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { onDone() }),
                decorationBox = { field -> Box(Modifier.padding(vertical = TmSpacing.xl)) { field() } },
            )
            trailing?.invoke()
        }
    }
}

@Preview
@Composable
private fun SettingsScreenPreview() = TmTheme {
    SettingsScreen(
        state = SettingsUiState(
            loaded = true,
            serverUrl = "http://192.168.1.3:8080",
            connection = ConnectionCheck.Done(ProbeResult.Reachable(42)),
        ),
        language = AppLanguage.Russian,
        onLanguage = {},
        onEvent = {},
    )
}
