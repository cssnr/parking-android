package org.cssnr.parking.ui.screens

import android.content.Intent
import android.os.Build
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.filled.BugReport
import androidx.compose.material.icons.filled.ColorLens
import androidx.compose.material.icons.filled.Contrast
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.rememberSliderState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import org.cssnr.parking.BuildConfig
import org.cssnr.parking.R
import org.cssnr.parking.data.SettingsRepository
import org.cssnr.parking.data.ThemeMode
import org.cssnr.parking.ui.AutomaticTrackingHeader
import org.cssnr.parking.ui.AutomaticTrackingStatus
import org.cssnr.parking.ui.components.SettingsGroup
import org.cssnr.parking.ui.components.SettingsTile
import org.cssnr.parking.ui.theme.ParKingTheme
import org.cssnr.parking.ui.theme.seedColorForHue
import org.cssnr.parking.ui.viewmodel.SettingsState
import org.cssnr.parking.ui.viewmodel.SettingsViewModel
import kotlin.math.roundToInt

@Composable
fun SettingsRoute(
    viewModel: SettingsViewModel = viewModel(),
    trackingStatus: AutomaticTrackingStatus? = null,
    onTrackingStatusClick: () -> Unit = {},
    onNavigateToAbout: () -> Unit = {},
    onNavigateToChat: () -> Unit = {},
) {
    val context = LocalContext.current
    val acraInfoLink = stringResource(R.string.acra_info_link)
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val current = settings ?: return

    SettingsScreen(
        settings = current,
        onHistoryDurationChange = viewModel::setHistoryDuration,
        onDynamicChange = viewModel::setDynamicColor,
        onSeedHueChange = viewModel::setSeedHue,
        onThemeModeChange = viewModel::setThemeMode,
        onPureBlackChange = viewModel::setPureBlack,
        onCrashReportingChange = viewModel::setCrashReporting,
        onCrashReportingDisable = viewModel::confirmCrashReportingDisable,
        onCrashReportingMoreInfo = {
            context.startActivity(
                Intent(Intent.ACTION_VIEW, acraInfoLink.toUri())
            )
        },
        trackingStatus = trackingStatus,
        onTrackingStatusClick = onTrackingStatusClick,
        onAboutClick = onNavigateToAbout,
        onChatClick = onNavigateToChat,
    )
}

@Composable
fun SettingsScreen(
    settings: SettingsState,
    onHistoryDurationChange: (Int) -> Unit,
    onDynamicChange: (Boolean) -> Unit,
    onSeedHueChange: (Float) -> Unit,
    onThemeModeChange: (ThemeMode) -> Unit,
    onPureBlackChange: (Boolean) -> Unit,
    onCrashReportingChange: (Boolean) -> Unit,
    onCrashReportingDisable: () -> Unit,
    onCrashReportingMoreInfo: () -> Unit,
    trackingStatus: AutomaticTrackingStatus? = null,
    onTrackingStatusClick: () -> Unit = {},
    onAboutClick: () -> Unit = {},
    onChatClick: () -> Unit = {},
) {
    var showCrashReportingDialog by rememberSaveable { mutableStateOf(false) }
    val appName = stringResource(R.string.app_name)
    val systemDark = isSystemInDarkTheme()
    val effectiveDark = when (settings.themeMode) {
        ThemeMode.SYSTEM -> systemDark
        ThemeMode.DARK -> true
        ThemeMode.LIGHT -> false
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.settings)) },
                actions = {
                    AutomaticTrackingHeader(
                        status = trackingStatus,
                        onClick = onTrackingStatusClick,
                    )
                },
            )
        },
        containerColor = MaterialTheme.colorScheme.surface,
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState()),
        ) {
            val historyLabels = listOf(
                stringResource(R.string.history_disabled),
                stringResource(R.string.history_1_week),
                stringResource(R.string.history_2_weeks),
                stringResource(R.string.history_1_month),
                stringResource(R.string.history_3_months),
                stringResource(R.string.history_6_months),
                stringResource(R.string.history_1_year),
            )
            SettingsGroup(
                title = stringResource(R.string.settings_group_application),
                tiles = listOf(
                    SettingsTile.Custom(
                        icon = rememberVectorPainter(Icons.Filled.History),
                        title = stringResource(R.string.settings_history),
                        summary = stringResource(R.string.settings_history_summary),
                        content = {
                            HistoryDurationSlider(
                                value = settings.historyDuration,
                                labels = historyLabels,
                                onSelect = onHistoryDurationChange,
                            )
                        },
                    ),
                ),
            )
            SettingsGroup(
                title = stringResource(R.string.settings_group_appearance),
                tiles = listOf(
                    SettingsTile.Custom(
                        icon = rememberVectorPainter(Icons.Filled.DarkMode),
                        title = stringResource(R.string.settings_theme_mode),
                        summary = stringResource(R.string.settings_theme_mode_summary),
                        content = {
                            ThemeModeSelector(
                                selected = settings.themeMode,
                                onSelect = onThemeModeChange,
                            )
                        },
                    ),
                    SettingsTile.Toggle(
                        icon = rememberVectorPainter(Icons.Filled.Contrast),
                        title = stringResource(R.string.settings_pure_black),
                        summary = stringResource(R.string.settings_pure_black_summary),
                        checked = settings.pureBlack,
                        enabled = effectiveDark,
                        onCheckedChange = onPureBlackChange,
                    ),
                    SettingsTile.Toggle(
                        icon = rememberVectorPainter(Icons.Filled.ColorLens),
                        title = stringResource(R.string.settings_dynamic_color),
                        summary = stringResource(
                            if (DYNAMIC_SUPPORTED) {
                                R.string.settings_dynamic_color_summary
                            } else {
                                R.string.settings_dynamic_color_unavailable
                            },
                        ),
                        checked = settings.dynamicColor && DYNAMIC_SUPPORTED,
                        enabled = DYNAMIC_SUPPORTED,
                        onCheckedChange = onDynamicChange,
                    ),
                    SettingsTile.Custom(
                        icon = rememberVectorPainter(Icons.Filled.Palette),
                        title = stringResource(R.string.settings_seed_color),
                        summary = stringResource(R.string.settings_seed_color_summary),
                        enabled = !settings.dynamicColor || !DYNAMIC_SUPPORTED,
                        content = {
                            SeedColorPicker(
                                seedHue = settings.seedHue,
                                enabled = !settings.dynamicColor || !DYNAMIC_SUPPORTED,
                                onSeedHueChange = onSeedHueChange,
                            )
                        },
                    ),
                ),
            )
            SettingsGroup(
                title = stringResource(R.string.settings_group_debug),
                tiles = listOf(
                    SettingsTile.Toggle(
                        icon = rememberVectorPainter(Icons.Filled.BugReport),
                        title = stringResource(R.string.settings_crash_reporting),
                        summary = stringResource(R.string.settings_crash_reporting_summary),
                        checked = settings.crashReporting,
                        onCheckedChange = { newValue ->
                            if (newValue) {
                                onCrashReportingChange(true)
                            } else if (settings.crashDisableCount >= SettingsRepository.MAX_CRASH_DISABLE_PROMPTS) {
                                onCrashReportingChange(false)
                            } else {
                                showCrashReportingDialog = true
                            }
                        },
                    ),
                ),
            )
            SettingsGroup(
                title = stringResource(R.string.settings_group_help),
                tiles = listOf(
                    SettingsTile.Link(
                        icon = rememberVectorPainter(Icons.AutoMirrored.Filled.Chat),
                        title = stringResource(R.string.settings_chat_support),
                        summary = stringResource(R.string.settings_chat_support_summary),
                        onClick = onChatClick,
                    ),
                ),
            )
            SettingsGroup(
                title = stringResource(R.string.settings_group_about),
                tiles = listOf(
                    SettingsTile.Link(
                        icon = rememberVectorPainter(Icons.Filled.Info),
                        title = stringResource(R.string.about_parking, appName),
                        summary = stringResource(
                            R.string.about_parking_summary,
                            appName,
                            BuildConfig.VERSION_NAME,
                            BuildConfig.VERSION_CODE,
                        ),
                        onClick = onAboutClick,
                    ),
                ),
            )
            Spacer(modifier = Modifier.height(CONTENT_BOTTOM_PADDING))
        }
    }

    if (showCrashReportingDialog) {
        AlertDialog(
            onDismissRequest = { showCrashReportingDialog = false },
            title = { Text(stringResource(R.string.acra_disable_title)) },
            text = { Text(stringResource(R.string.acra_disable_message)) },
            confirmButton = {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.Start,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    TextButton(onClick = onCrashReportingMoreInfo) {
                        Text(stringResource(R.string.acra_disable_more_info))
                    }
                    Spacer(modifier = Modifier.weight(1f))
                    TextButton(onClick = { showCrashReportingDialog = false }) {
                        Text(stringResource(R.string.acra_disable_cancel))
                    }
                    TextButton(
                        onClick = {
                            showCrashReportingDialog = false
                            onCrashReportingDisable()
                        }
                    ) {
                        Text(stringResource(R.string.acra_disable_confirm))
                    }
                }
            },
        )
    }
}

@Preview(showBackground = true)
@Composable
fun SettingsScreenPreview() {
    ParKingTheme {
        SettingsScreen(
            settings = SettingsState(
                historyDuration = 4,
                crashReporting = true,
                crashDisableCount = 0,
                dynamicColor = false,
                seedHue = SettingsRepository.DEFAULT_SEED_HUE,
                themeMode = ThemeMode.SYSTEM,
                pureBlack = false,
            ),
            onHistoryDurationChange = {},
            onDynamicChange = {},
            onSeedHueChange = {},
            onThemeModeChange = {},
            onPureBlackChange = {},
            onCrashReportingChange = {},
            onCrashReportingDisable = {},
            onCrashReportingMoreInfo = {},
        )
    }
}

/**
 * Discrete M3 slider with 7 stops:
 * Disabled | 1 week | 2 weeks | 1 month | 3 months | 6 months | 1 year.
 *
 * 7 stops on 0f..6f means 5 intermediate steps, which draws the notch/tick at
 * each stop. Persists only onValueChangeFinished to avoid DataStore writes
 * on every drag frame.
 */
@Composable
private fun HistoryDurationSlider(
    value: Int,
    labels: List<String>,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val coerced = value.coerceIn(0, labels.lastIndex)
    val sliderState = rememberSliderState(
        value = coerced.toFloat(),
        steps = labels.size - 2,
        trackRange = 0f..labels.lastIndex.toFloat(),
    )
    LaunchedEffect(coerced) {
        sliderState.value = coerced.toFloat()
    }
    Column(modifier = modifier.fillMaxWidth()) {
        Slider(
            state = sliderState,
            onValueChange = { sliderState.value = it },
            onValueChangeFinished = {
                onSelect(sliderState.value.roundToInt().coerceIn(0, labels.lastIndex))
            },
        )
        Text(
            text = labels[sliderState.value.roundToInt().coerceIn(0, labels.lastIndex)],
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.primary,
        )
    }
}

private val CONTENT_BOTTOM_PADDING = 16.dp
private val PICKER_SWATCH_SIZE = 36.dp
private val PICKER_ROW_GAP = 6.dp
private val PICKER_TRACK_HEIGHT = 40.dp

private val DYNAMIC_SUPPORTED = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S

/**
 * Rainbow hue picker: one M3 Slider over a hue gradient track plus a preview swatch.
 *
 * The persisted value is the hue itself, so slider, preview, and theme all render
 * [seedColorForHue] of one number and can never disagree. The DataStore write happens in
 * `onValueChangeFinished`, not on every drag frame.
 * [enabled] only switches the Slider's hit handling here; the row dims the whole tile
 * (title included) through [SettingsTile.Custom.enabled], like the ParKing tiles do.
 */
@Composable
private fun SeedColorPicker(
    seedHue: Float,
    enabled: Boolean,
    onSeedHueChange: (Float) -> Unit,
) {
    val sliderState = rememberSliderState(
        value = seedHue,
        trackRange = 0f..360f,
    )
    LaunchedEffect(seedHue) {
        sliderState.value = seedHue
    }
    val preview = seedColorForHue(sliderState.value)
    val hex = String.format("#%06X", 0xFFFFFF and preview.toArgb())

    Column(
        horizontalAlignment = Alignment.Start,
        verticalArrangement = Arrangement.spacedBy(PICKER_ROW_GAP),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(PICKER_SWATCH_SIZE)
                    .clip(CircleShape)
                    .background(preview),
            )
            Text(
                text = hex,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .fillMaxWidth()
                .height(PICKER_TRACK_HEIGHT)
                .clip(RoundedCornerShape(PICKER_TRACK_HEIGHT / 2))
                .background(Brush.horizontalGradient(HUE_GRADIENT)),
        ) {
            Slider(
                state = sliderState,
                onValueChange = { sliderState.value = it },
                enabled = enabled,
                onValueChangeFinished = { onSeedHueChange(sliderState.value) },
                colors = SliderDefaults.colors(
                    activeTrackColor = Color.Transparent,
                    inactiveTrackColor = Color.Transparent,
                ),
            )
        }
    }
}

private val HUE_GRADIENT: List<Color> = (0..360 step 30).map { seedColorForHue(it.toFloat()) }

@Composable
private fun ThemeModeSelector(
    selected: ThemeMode,
    onSelect: (ThemeMode) -> Unit,
) {
    val options = listOf(
        ThemeMode.SYSTEM to stringResource(R.string.settings_theme_system),
        ThemeMode.DARK to stringResource(R.string.settings_theme_dark),
        ThemeMode.LIGHT to stringResource(R.string.settings_theme_light),
    )
    SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
        options.forEachIndexed { index, option ->
            val mode = option.first
            val label = option.second
            SegmentedButton(
                selected = selected == mode,
                onClick = { onSelect(mode) },
                shape = SegmentedButtonDefaults.itemShape(index = index, count = options.size),
                icon = {},
                label = { Text(label) },
            )
        }
    }
}