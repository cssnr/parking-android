package org.cssnr.parking.chat

import android.Manifest
import android.annotation.SuppressLint
import android.bluetooth.BluetoothManager
import android.content.Context
import android.content.pm.PackageManager
import android.location.LocationManager
import android.os.Build
import android.os.PowerManager
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import org.cssnr.parking.BuildConfig
import org.cssnr.parking.R
import org.cssnr.parking.data.AutomaticRepository
import org.cssnr.parking.data.HistoryRepository
import org.cssnr.parking.data.SettingsRepository
import org.cssnr.parking.data.db.AppDatabase
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

/**
 * Builds the live app/device context section appended to the bundled chat instructions.
 *
 * Sent on every message so permissions, toggles, and history stats are current.
 * Deliberately excludes precise coordinates, street addresses, and Bluetooth MAC
 * addresses; only device names, counts, and timestamps are included.
 */
suspend fun buildSupportContext(context: Context): String = withContext(Dispatchers.IO) {
    val appContext = context.applicationContext
    val automaticRepository = AutomaticRepository(appContext)
    val settingsRepository = SettingsRepository(appContext)

    val automaticEnabled = automaticRepository.automaticEnabled.first()
    val selectedAddresses = automaticRepository.selectedBluetoothDevices.first()
    val failureNotificationsEnabled = automaticRepository.failureNotificationsEnabled.first()
    val historyDuration = settingsRepository.historyDuration.first()

    val fineLocationGranted = appContext.isPermissionGranted(Manifest.permission.ACCESS_FINE_LOCATION)
    val coarseLocationGranted = appContext.isPermissionGranted(Manifest.permission.ACCESS_COARSE_LOCATION)
    val locationGranted = fineLocationGranted || coarseLocationGranted
    val backgroundLocationGranted = Build.VERSION.SDK_INT < Build.VERSION_CODES.Q ||
        appContext.isPermissionGranted(Manifest.permission.ACCESS_BACKGROUND_LOCATION)
    val bluetoothConnectGranted = hasBluetoothConnectPermission(appContext)
    val systemLocationEnabled = isSystemLocationEnabled(appContext)
    val bluetoothRadioEnabled = isBluetoothRadioEnabled(appContext)
    val bondedNamesByAddress = getBondedDeviceNames(appContext)

    val historyRepository = HistoryRepository(AppDatabase.getDatabase(appContext))
    val totalRecords = historyRepository.count()
    val recordsWithoutLocation = historyRepository.countWithoutLocation()
    val latestRecord = historyRepository.getLatest()

    val historyLabels = listOf(
        R.string.history_disabled,
        R.string.history_1_week,
        R.string.history_2_weeks,
        R.string.history_1_month,
        R.string.history_3_months,
        R.string.history_6_months,
        R.string.history_1_year,
    )
    val pruneHistoryLabel = appContext.getString(
        historyLabels[historyDuration.coerceIn(0, historyLabels.lastIndex)],
    )

    // Mirrors rememberAutomaticTrackingStatus() in ui/AutomaticTrackingStatus.kt.
    val trackingIssues = buildList {
        if (!locationGranted) add("Location permission missing")
        if (!backgroundLocationGranted) add("Background Location permission missing")
        if (!bluetoothConnectGranted) add("Bluetooth permission missing")
        if (selectedAddresses.isEmpty()) add("No Bluetooth device selected")
    }
    val trackingStatus = when {
        !automaticEnabled -> "Disabled"
        trackingIssues.isEmpty() -> "Enabled"
        else -> "Error (${trackingIssues.joinToString("; ")})"
    }

    val manufacturer = Build.MANUFACTURER.orEmpty().trim()
    val model = Build.MODEL.orEmpty().trim()
    val deviceLabel = when {
        manufacturer.isEmpty() -> model.ifEmpty { "Unknown" }
        model.startsWith(manufacturer, ignoreCase = true) -> model
        else -> "${manufacturer.replaceFirstChar { it.uppercaseChar() }} $model"
    }
    val localeTag = appContext.resources.configuration.locales.let {
        if (it.isEmpty) Locale.getDefault() else it[0]
    }.toLanguageTag()

    val powerManager = appContext.getSystemService(PowerManager::class.java)
    val batteryOptimization = when {
        powerManager == null -> "Unknown"
        powerManager.isIgnoringBatteryOptimizations(appContext.packageName) ->
            "Not optimized (exempt from battery optimization)"
        else -> "Optimized (standard battery/Doze restrictions apply)"
    }

    val locationPermissionLabel = when {
        fineLocationGranted -> "Granted (precise / fine location)"
        coarseLocationGranted -> "Granted (approximate / coarse location only, precise not granted)"
        else -> "Not granted"
    }
    val backgroundLocationLabel = if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) {
        "Not required (Android 9 / API 28 or below)"
    } else {
        if (backgroundLocationGranted) "Granted (Allow all the time)" else "Not granted"
    }
    val bluetoothPermissionLabel = if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) {
        "Not required at runtime (Android 11 / API 30 or below)"
    } else {
        if (bluetoothConnectGranted) "Granted (Nearby devices)" else "Not granted"
    }
    val notificationsEnabledInSystem = NotificationManagerCompat.from(appContext)
        .areNotificationsEnabled()
    val notificationsPermissionLabel = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        val runtimeGranted = appContext.isPermissionGranted(Manifest.permission.POST_NOTIFICATIONS)
        when {
            runtimeGranted && notificationsEnabledInSystem -> "Granted (notifications enabled)"
            runtimeGranted -> "Runtime permission granted, but notifications disabled in system settings"
            else -> "Not granted"
        }
    } else {
        if (notificationsEnabledInSystem) "Enabled" else "Disabled in system notification settings"
    }
    val bluetoothRadioLabel = when (bluetoothRadioEnabled) {
        null -> "Unknown (Bluetooth permission not granted)"
        true -> "On"
        false -> "Off"
    }

    val latestRecordLabel = latestRecord?.let { record ->
        val timestamp = SimpleDateFormat("yyyy-MM-dd HH:mm:ss Z", Locale.US)
            .format(Date(record.timestamp))
        val locationState = if (record.hasFix) "location recorded" else "Location not recorded"
        "$timestamp ($locationState)"
    } ?: "None yet"

    listOf(
        """
        ## Current User Context (Auto-Collected)

        Collected on the user's device when this message was sent. Use these values directly to answer and troubleshoot instead of asking the user for details already listed here (app version, Android version, device model, permissions, toggles). These are the current values. Your earlier replies were based on the values at the time, which you can no longer see. If an earlier reply differs from these values, the setting changed in between, so the earlier reply was not a mistake: do not apologize or correct it, just answer using the current value. GPS coordinates, street addresses, and Bluetooth MAC addresses are intentionally omitted for privacy.
        """.trimIndent(),
        """
        ### App Info
        - **Version Name:** ${BuildConfig.VERSION_NAME}
        - **Version Code:** ${BuildConfig.VERSION_CODE}
        - **Application ID:** ${BuildConfig.APPLICATION_ID}
        - **Build Type:** ${BuildConfig.BUILD_TYPE}
        """.trimIndent(),
        """
        ### Device & OS
        - **Device:** $deviceLabel
        - **Android Version:** ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})
        - **Locale:** $localeTag
        - **Time Zone:** ${TimeZone.getDefault().id}
        - **Battery Optimization:** $batteryOptimization
        """.trimIndent(),
        """
        ### Permissions & System State
        - **Location Permission:** $locationPermissionLabel
        - **Background Location Permission:** $backgroundLocationLabel
        - **Bluetooth Permission:** $bluetoothPermissionLabel
        - **Notifications Permission:** $notificationsPermissionLabel
        - **System Location Services (GPS):** ${if (systemLocationEnabled) "Enabled" else "Disabled"}
        - **Bluetooth Radio:** $bluetoothRadioLabel
        """.trimIndent(),
        """
        ### App Settings & Automatic Tracking
        - **Automatic Parking:** ${if (automaticEnabled) "Enabled" else "Disabled"}
        - **Automatic Tracking Status:** $trackingStatus
        - **Selected Bluetooth Devices:** ${formatSelectedDevices(selectedAddresses, bondedNamesByAddress)}
        - **Failure Notifications:** ${if (failureNotificationsEnabled) "Enabled" else "Disabled"}
        - **Prune History (History Retention):** $pruneHistoryLabel
        """.trimIndent(),
        """
        ### Parking History Summary (Counts Only, No Locations)
        - **Total Records:** $totalRecords
        - **Records Without Location:** $recordsWithoutLocation (shown as "Location not recorded" in History)
        - **Latest Parking Record:** $latestRecordLabel
        """.trimIndent(),
    ).joinToString("\n\n")
}

private fun Context.isPermissionGranted(permission: String): Boolean =
    ContextCompat.checkSelfPermission(this, permission) == PackageManager.PERMISSION_GRANTED

private fun hasBluetoothConnectPermission(context: Context): Boolean =
    Build.VERSION.SDK_INT < Build.VERSION_CODES.S ||
        context.isPermissionGranted(Manifest.permission.BLUETOOTH_CONNECT)

private fun isSystemLocationEnabled(context: Context): Boolean {
    val locationManager = context.getSystemService(LocationManager::class.java) ?: return false
    return runCatching {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            locationManager.isLocationEnabled
        } else {
            locationManager.isProviderEnabled(LocationManager.GPS_PROVIDER) ||
                locationManager.isProviderEnabled(LocationManager.NETWORK_PROVIDER)
        }
    }.getOrDefault(false)
}

@SuppressLint("MissingPermission")
private fun isBluetoothRadioEnabled(context: Context): Boolean? {
    if (!hasBluetoothConnectPermission(context)) return null
    return runCatching {
        context.getSystemService(BluetoothManager::class.java)?.adapter?.isEnabled
    }.getOrNull()
}

@SuppressLint("MissingPermission")
private fun getBondedDeviceNames(context: Context): Map<String, String>? {
    if (!hasBluetoothConnectPermission(context)) return null
    return runCatching {
        context.getSystemService(BluetoothManager::class.java)
            ?.adapter
            ?.bondedDevices
            ?.associate { device ->
                device.address to (device.name ?: "Unnamed device")
            }
    }.getOrNull()
}

private fun formatSelectedDevices(
    selectedAddresses: Set<String>,
    bondedNamesByAddress: Map<String, String>?,
): String {
    if (selectedAddresses.isEmpty()) return "None selected"
    if (bondedNamesByAddress == null) {
        return "${selectedAddresses.size} selected (names unavailable without Bluetooth permission)"
    }
    val pairedNames = selectedAddresses.mapNotNull { address ->
        bondedNamesByAddress[address]?.cleanSingleLine()
    }
    val unpairedCount = selectedAddresses.size - pairedNames.size
    return buildString {
        if (pairedNames.isEmpty()) {
            append("${selectedAddresses.size} selected; none currently paired in Android Bluetooth settings")
        } else {
            append("${selectedAddresses.size} selected: ")
            append(pairedNames.joinToString(", ") { "\"$it\"" })
        }
        if (unpairedCount > 0 && pairedNames.isNotEmpty()) {
            append("; $unpairedCount no longer paired in Android Bluetooth settings")
        }
    }
}

private fun String.cleanSingleLine(): String =
    replace(Regex("\\s+"), " ").trim()
