package io.github.hesoyam.battery.data.settings

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.doublePreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

enum class ThemeMode { SYSTEM, DARK, LIGHT }

enum class SignOverride { AUTO, STANDARD, INVERTED }

data class AppSettings(
    val onboardingDone: Boolean = false,
    /** Continuous session recording with a foreground service while charging (needs consent). */
    val detailedRecording: Boolean = false,
    /** Sparse WorkManager snapshots (every 30 min) for discharge history and widgets. */
    val backgroundSnapshots: Boolean = true,
    /** Record at 1 s instead of 5 s (Charging Lab). */
    val highResolutionRecording: Boolean = false,
    val liveNotification: Boolean = true,
    val alert80: Boolean = false,
    val alert90: Boolean = false,
    val alert100: Boolean = true,
    val overheatAlert: Boolean = true,
    val overheatThresholdC: Double = 42.0,
    val chargeCompleteAlert: Boolean = false,
    val statsTempThresholdC: Double = 40.0,
    val theme: ThemeMode = ThemeMode.SYSTEM,
    val keepScreenOnLive: Boolean = false,
    /** User-provided design capacity; overrides the system value when set. */
    val designCapacityOverrideMah: Int? = null,
    /** Pack multiplier for dual-cell phones (1 or 2). */
    val currentScale: Double = 1.0,
    val signOverride: SignOverride = SignOverride.AUTO,
    val useShizuku: Boolean = false,
    /** Hold a partial wake lock while recording on charger power, for regular samples with the screen off. */
    val wakeLockWhileCharging: Boolean = false,
    /** Set when Android refused to start the recorder from the background on the last connection. */
    val recorderStartBlocked: Boolean = false,
)

@Singleton
class SettingsRepository @Inject constructor(@param:ApplicationContext private val context: Context) {

    private val store: DataStore<Preferences> get() = context.settingsStore

    val settings: Flow<AppSettings> = store.data.map { fromPrefs(it) }

    private fun fromPrefs(p: Preferences): AppSettings {
        val d = AppSettings()
        return AppSettings(
            onboardingDone = p[K.onboarding] ?: d.onboardingDone,
            detailedRecording = p[K.detailed] ?: d.detailedRecording,
            backgroundSnapshots = p[K.snapshots] ?: d.backgroundSnapshots,
            highResolutionRecording = p[K.highRes] ?: d.highResolutionRecording,
            liveNotification = p[K.liveNotif] ?: d.liveNotification,
            alert80 = p[K.a80] ?: d.alert80,
            alert90 = p[K.a90] ?: d.alert90,
            alert100 = p[K.a100] ?: d.alert100,
            overheatAlert = p[K.overheat] ?: d.overheatAlert,
            overheatThresholdC = p[K.overheatT] ?: d.overheatThresholdC,
            chargeCompleteAlert = p[K.complete] ?: d.chargeCompleteAlert,
            statsTempThresholdC = p[K.statsT] ?: d.statsTempThresholdC,
            theme = p[K.theme]?.let { runCatching { ThemeMode.valueOf(it) }.getOrNull() } ?: d.theme,
            keepScreenOnLive = p[K.keepOn] ?: d.keepScreenOnLive,
            designCapacityOverrideMah = p[K.design]?.takeIf { it > 0 },
            currentScale = p[K.scale] ?: d.currentScale,
            signOverride = p[K.sign]?.let { runCatching { SignOverride.valueOf(it) }.getOrNull() } ?: d.signOverride,
            useShizuku = p[K.shizuku] ?: d.useShizuku,
            wakeLockWhileCharging = p[K.wakeLock] ?: d.wakeLockWhileCharging,
            recorderStartBlocked = p[K.blocked] ?: d.recorderStartBlocked,
        )
    }

    suspend fun current(): AppSettings = settings.first()

    suspend fun update(transform: (AppSettings) -> AppSettings) {
        store.edit { p ->
            val s = transform(fromPrefs(p))
            p[K.onboarding] = s.onboardingDone
            p[K.detailed] = s.detailedRecording
            p[K.snapshots] = s.backgroundSnapshots
            p[K.highRes] = s.highResolutionRecording
            p[K.liveNotif] = s.liveNotification
            p[K.a80] = s.alert80
            p[K.a90] = s.alert90
            p[K.a100] = s.alert100
            p[K.overheat] = s.overheatAlert
            p[K.overheatT] = s.overheatThresholdC
            p[K.complete] = s.chargeCompleteAlert
            p[K.statsT] = s.statsTempThresholdC
            p[K.theme] = s.theme.name
            p[K.keepOn] = s.keepScreenOnLive
            p[K.design] = s.designCapacityOverrideMah ?: 0
            p[K.scale] = s.currentScale
            p[K.sign] = s.signOverride.name
            p[K.shizuku] = s.useShizuku
            p[K.wakeLock] = s.wakeLockWhileCharging
            p[K.blocked] = s.recorderStartBlocked
        }
    }

    private object K {
        val onboarding = booleanPreferencesKey("onboarding_done")
        val detailed = booleanPreferencesKey("detailed_recording")
        val snapshots = booleanPreferencesKey("background_snapshots")
        val highRes = booleanPreferencesKey("high_res_recording")
        val liveNotif = booleanPreferencesKey("live_notification")
        val a80 = booleanPreferencesKey("alert_80")
        val a90 = booleanPreferencesKey("alert_90")
        val a100 = booleanPreferencesKey("alert_100")
        val overheat = booleanPreferencesKey("overheat_alert")
        val overheatT = doublePreferencesKey("overheat_threshold")
        val complete = booleanPreferencesKey("charge_complete_alert")
        val statsT = doublePreferencesKey("stats_temp_threshold")
        val theme = stringPreferencesKey("theme")
        val keepOn = booleanPreferencesKey("keep_screen_on_live")
        val design = intPreferencesKey("design_capacity_override")
        val scale = doublePreferencesKey("current_scale")
        val sign = stringPreferencesKey("sign_override")
        val shizuku = booleanPreferencesKey("use_shizuku")
        val wakeLock = booleanPreferencesKey("wake_lock_while_charging")
        val blocked = booleanPreferencesKey("recorder_start_blocked")
    }
}

private val Context.settingsStore: DataStore<Preferences> by preferencesDataStore(name = "settings")
