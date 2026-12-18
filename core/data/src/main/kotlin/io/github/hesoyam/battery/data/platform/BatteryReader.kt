package io.github.hesoyam.battery.data.platform

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import android.os.Build
import android.os.PowerManager
import androidx.core.content.ContextCompat
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import javax.inject.Inject
import javax.inject.Singleton

/** The only class that talks to the Android battery APIs directly. */
@Singleton
class BatteryReader @Inject constructor(@param:ApplicationContext private val context: Context) {

    private val batteryManager = context.getSystemService(BatteryManager::class.java)
    private val powerManager = context.getSystemService(PowerManager::class.java)

    /** Reads the sticky broadcast (no receiver is registered, so this costs nothing to keep). */
    fun stickyIntent(): Intent? =
        ContextCompat.registerReceiver(context, null, IntentFilter(Intent.ACTION_BATTERY_CHANGED), ContextCompat.RECEIVER_NOT_EXPORTED)

    fun read(now: Long = System.currentTimeMillis()): RawBatteryReading? {
        val intent = stickyIntent() ?: return null
        return fromIntent(intent, now)
    }

    fun fromIntent(intent: Intent, now: Long = System.currentTimeMillis()): RawBatteryReading {
        val extras = intent.extras
        val all = buildMap {
            extras?.keySet()?.sorted()?.forEach { key ->
                @Suppress("DEPRECATION")
                put(key, extras.get(key)?.toString() ?: "null")
            }
        }
        fun optInt(key: String): Int? = if (extras?.containsKey(key) == true) intent.getIntExtra(key, Int.MIN_VALUE).takeIf { it != Int.MIN_VALUE } else null
        return RawBatteryReading(
            timestamp = now,
            level = intent.getIntExtra(BatteryManager.EXTRA_LEVEL, -1),
            scale = intent.getIntExtra(BatteryManager.EXTRA_SCALE, -1),
            status = intent.getIntExtra(BatteryManager.EXTRA_STATUS, BatteryManager.BATTERY_STATUS_UNKNOWN),
            plugged = intent.getIntExtra(BatteryManager.EXTRA_PLUGGED, -1),
            health = intent.getIntExtra(BatteryManager.EXTRA_HEALTH, BatteryManager.BATTERY_HEALTH_UNKNOWN),
            voltageExtra = intent.getIntExtra(BatteryManager.EXTRA_VOLTAGE, -1),
            temperatureExtra = intent.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, Int.MIN_VALUE),
            technology = intent.getStringExtra(BatteryManager.EXTRA_TECHNOLOGY),
            present = intent.getBooleanExtra(BatteryManager.EXTRA_PRESENT, true),
            cycleCountExtra = optInt(EXTRA_CYCLE_COUNT),
            chargingStatusExtra = optInt(EXTRA_CHARGING_STATUS),
            maxChargingCurrentExtra = optInt(EXTRA_MAX_CHARGING_CURRENT),
            maxChargingVoltageExtra = optInt(EXTRA_MAX_CHARGING_VOLTAGE),
            chargeCounterExtra = optInt(EXTRA_CHARGE_COUNTER),
            allExtras = all,
            currentNow = intProperty(BatteryManager.BATTERY_PROPERTY_CURRENT_NOW),
            currentAverage = intProperty(BatteryManager.BATTERY_PROPERTY_CURRENT_AVERAGE),
            chargeCounter = batteryManager?.getIntProperty(BatteryManager.BATTERY_PROPERTY_CHARGE_COUNTER) ?: Int.MIN_VALUE,
            capacityProperty = batteryManager?.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY) ?: Int.MIN_VALUE,
            energyCounter = batteryManager?.getLongProperty(BatteryManager.BATTERY_PROPERTY_ENERGY_COUNTER) ?: Long.MIN_VALUE,
            statusProperty = if (Build.VERSION.SDK_INT >= 26) batteryManager?.getIntProperty(BatteryManager.BATTERY_PROPERTY_STATUS) ?: Int.MIN_VALUE else Int.MIN_VALUE,
            chargeTimeRemainingMs = if (Build.VERSION.SDK_INT >= 28) batteryManager?.computeChargeTimeRemaining() ?: -1 else -1,
            isInteractive = powerManager?.isInteractive,
        )
    }

    /**
     * `CURRENT_NOW` is documented as an int property; a few HALs only answer the long variant.
     * Prefer the int value and fall back to the long one when the int one is a sentinel.
     */
    private fun intProperty(id: Int): Long {
        val bm = batteryManager ?: return Long.MIN_VALUE
        val i = bm.getIntProperty(id)
        if (i != Int.MIN_VALUE && i != 0) return i.toLong()
        val l = bm.getLongProperty(id)
        return if (l != Long.MIN_VALUE && l != 0L) l else i.toLong()
    }

    /** Emits every `ACTION_BATTERY_CHANGED` while collected; unregisters on cancellation. */
    fun changes(): Flow<Intent> = callbackFlow {
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(context: Context, intent: Intent) {
                trySend(intent)
            }
        }
        ContextCompat.registerReceiver(context, receiver, IntentFilter(Intent.ACTION_BATTERY_CHANGED), ContextCompat.RECEIVER_NOT_EXPORTED)
        awaitClose { context.unregisterReceiver(receiver) }
    }

    companion object {
        // Public since API 34; the string values are stable and readable on older releases too.
        const val EXTRA_CYCLE_COUNT = "android.os.extra.CYCLE_COUNT"
        const val EXTRA_CHARGING_STATUS = "android.os.extra.CHARGING_STATUS"
        // Hidden AOSP extras (BatteryService); µA and µV.
        const val EXTRA_MAX_CHARGING_CURRENT = "max_charging_current"
        const val EXTRA_MAX_CHARGING_VOLTAGE = "max_charging_voltage"
        const val EXTRA_CHARGE_COUNTER = "charge_counter"
    }
}
