package org.cssnr.parking.ui.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import org.cssnr.parking.data.SettingsRepository
import org.cssnr.parking.data.ThemeMode

data class SettingsState(
    val historyDuration: Int = SettingsRepository.DEFAULT_HISTORY,
    val crashReporting: Boolean = true,
    val crashDisableCount: Int = 0,
    val dynamicColor: Boolean = true,
    val seedHue: Float = SettingsRepository.DEFAULT_SEED_HUE,
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val pureBlack: Boolean = false,
)

class SettingsViewModel(application: Application) : AndroidViewModel(application) {

    private val settingsRepository = SettingsRepository(application)

    val settings: StateFlow<SettingsState?> = combine(
        combine(
            settingsRepository.historyDuration,
            settingsRepository.crashReporting,
            settingsRepository.crashDisableCount,
        ) { historyDuration, crashReporting, crashDisableCount ->
            Triple(historyDuration, crashReporting, crashDisableCount)
        },
        combine(
            settingsRepository.dynamicColor,
            settingsRepository.seedHue,
            settingsRepository.themeMode,
            settingsRepository.pureBlack,
        ) { dynamicColor, seedHue, themeMode, pureBlack ->
            SettingsState(
                dynamicColor = dynamicColor,
                seedHue = seedHue,
                themeMode = themeMode,
                pureBlack = pureBlack,
            )
        },
    ) { app, appearance ->
        SettingsState(
            historyDuration = app.first,
            crashReporting = app.second,
            crashDisableCount = app.third,
            dynamicColor = appearance.dynamicColor,
            seedHue = appearance.seedHue,
            themeMode = appearance.themeMode,
            pureBlack = appearance.pureBlack,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.Eagerly,
        initialValue = null,
    )

    val historyDuration: StateFlow<Int> = settingsRepository.historyDuration
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.Eagerly,
            initialValue = SettingsRepository.DEFAULT_HISTORY,
        )

    val crashReporting: StateFlow<Boolean> = settingsRepository.crashReporting
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.Eagerly,
            initialValue = true,
        )

    val crashDisableCount: StateFlow<Int> = settingsRepository.crashDisableCount
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.Eagerly,
            initialValue = 0,
        )

    fun setHistoryDuration(index: Int) {
        viewModelScope.launch {
            settingsRepository.setHistoryDuration(index)
        }
    }

    fun setCrashReporting(enabled: Boolean) {
        viewModelScope.launch {
            settingsRepository.setCrashReporting(enabled)
        }
    }

    fun confirmCrashReportingDisable() {
        viewModelScope.launch {
            settingsRepository.confirmCrashReportingDisable()
        }
    }

    fun setDynamicColor(enabled: Boolean) {
        viewModelScope.launch {
            settingsRepository.setDynamicColor(enabled)
        }
    }

    fun setSeedHue(hue: Float) {
        viewModelScope.launch {
            settingsRepository.setSeedHue(hue)
        }
    }

    fun setThemeMode(mode: ThemeMode) {
        viewModelScope.launch {
            settingsRepository.setThemeMode(mode)
        }
    }

    fun setPureBlack(enabled: Boolean) {
        viewModelScope.launch {
            settingsRepository.setPureBlack(enabled)
        }
    }
}