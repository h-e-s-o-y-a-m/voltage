package io.github.hesoyam.battery.ui

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import io.github.hesoyam.battery.R
import io.github.hesoyam.battery.designsystem.theme.Palette
import io.github.hesoyam.battery.model.Availability
import io.github.hesoyam.battery.model.ChargingState
import io.github.hesoyam.battery.model.ClassificationReason
import io.github.hesoyam.battery.model.Confidence
import io.github.hesoyam.battery.model.DataSource
import io.github.hesoyam.battery.model.Measurement
import io.github.hesoyam.battery.model.PowerSource
import io.github.hesoyam.battery.model.SystemBatteryHealth
import java.text.DateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs

/** Locale-aware number formatting with fixed decimals (tabular figures come from the type style). */
object Fmt {
    /** Localized unit symbols; refreshed from resources on every Activity/App start. */
    data class Units(val w: String = "W", val v: String = "V", val ma: String = "mA", val mah: String = "mAh", val wh: String = "Wh", val c: String = "°C", val pctH: String = "%/h")
    @Volatile var u: Units = Units()
        private set
    fun init(context: Context) {
        u = Units(
            context.getString(R.string.unit_w), context.getString(R.string.unit_v), context.getString(R.string.unit_ma),
            context.getString(R.string.unit_mah), context.getString(R.string.unit_wh), context.getString(R.string.unit_c),
            context.getString(R.string.unit_pct_h),
        )
    }

    private fun locale(): Locale = Locale.getDefault()
    private fun notZero(text: String): Boolean = text.any { Character.digit(it, 10) > 0 }
    /** A real minus sign is as wide as a digit; "-0,0" is shown as zero. */
    private fun sign(text: String): String = if (text.startsWith("-")) text.drop(1).let { t -> if (notZero(t)) "\u2212$t" else t } else text
    fun d(v: Double, decimals: Int): String = sign(String.format(locale(), "%.${decimals}f", v))
    fun watts(w: Double): String = d(w, if (abs(w) < 10) 2 else 1)
    fun volts(mv: Int): String = d(mv / 1000.0, 2)
    fun ma(ma: Int): String = sign(String.format(locale(), "%,d", ma))
    fun temp(c: Double): String = d(c, 1)
    /** Axis ticks: only as many decimals as the value needs. */
    fun tick(v: Double): String = d(v, if (abs(v % 1.0) < 1e-6) 0 else if (abs(v * 10 % 1.0) < 1e-6) 1 else 2)
    fun pct(p: Int): String = p.toString()
    fun mah(v: Double): String = String.format(locale(), "%,.0f", v)
    fun signed(v: Double, decimals: Int): String = d(v, decimals).let { if (v > 0 && notZero(it)) "+$it" else it }
    fun time(ts: Long): String = DateFormat.getTimeInstance(DateFormat.SHORT, locale()).format(Date(ts))
    fun dateTime(ts: Long): String = DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT, locale()).format(Date(ts))
    fun date(ts: Long): String = DateFormat.getDateInstance(DateFormat.MEDIUM, locale()).format(Date(ts))
}

fun Context.duration(ms: Long): String {
    val totalMin = ms / 60_000
    return when {
        ms <= 0 -> getString(R.string.duration_m, 0)
        ms < 60_000 -> getString(R.string.duration_less_minute)
        totalMin < 60 -> getString(R.string.duration_m, totalMin.toInt())
        else -> getString(R.string.duration_hm, (totalMin / 60).toInt(), (totalMin % 60).toInt())
    }
}

/** A label used inside a sentence: "Wall charger" loses its capital, "USB port" keeps it. */
fun String.midSentence(): String = if (length > 1 && this[1].isLowerCase()) replaceFirstChar { it.lowercase() } else this

@Composable
fun durationText(ms: Long): String = LocalContext.current.duration(ms)

fun Confidence.label(): Int = when (this) {
    Confidence.CONFIRMED -> R.string.conf_confirmed
    Confidence.ESTIMATED -> R.string.conf_estimated
    Confidence.POSSIBLE -> R.string.conf_possible
    Confidence.UNKNOWN -> R.string.conf_unknown
}

fun Confidence.description(): Int = when (this) {
    Confidence.CONFIRMED -> R.string.conf_confirmed_desc
    Confidence.ESTIMATED -> R.string.conf_estimated_desc
    Confidence.POSSIBLE -> R.string.conf_possible_desc
    Confidence.UNKNOWN -> R.string.conf_unknown_desc
}

fun DataSource.label(): Int = when (this) {
    DataSource.BATTERY_MANAGER -> R.string.src_battery_manager
    DataSource.BATTERY_BROADCAST -> R.string.src_battery_broadcast
    DataSource.OEM_INTERFACE -> R.string.src_oem
    DataSource.SYSTEM_RESOURCES -> R.string.src_system_resources
    DataSource.PRIVILEGED_SHELL -> R.string.src_privileged
    DataSource.EXTERNAL_METER -> R.string.src_external
    DataSource.USER_INPUT -> R.string.src_user
    DataSource.CALCULATED -> R.string.src_calculated
    DataSource.HISTORY -> R.string.src_history
    DataSource.PREDICTION -> R.string.src_prediction
    DataSource.BUILD_INFO -> R.string.src_build
}

fun Availability.label(): Int = when (this) {
    Availability.AVAILABLE -> R.string.not_applicable
    Availability.NOT_SUPPORTED -> R.string.not_available
    Availability.COLLECTING -> R.string.collecting
    Availability.REQUIRES_PRIVILEGE -> R.string.requires_privilege
    Availability.REQUIRES_EXTERNAL_METER -> R.string.requires_meter
    Availability.NOT_APPLICABLE -> R.string.not_applicable
    Availability.ERROR -> R.string.read_error
}

/** Text for a missing measurement: explains why instead of showing zero. */
fun Context.missing(m: Measurement<*>): String = getString(m.availability.label())

fun ChargingState.label(): Int = when (this) {
    ChargingState.CHARGING -> R.string.state_charging
    ChargingState.FAST_CHARGING -> R.string.state_fast
    ChargingState.SLOW_CHARGING -> R.string.state_slow
    ChargingState.WIRELESS_CHARGING -> R.string.state_wireless
    ChargingState.DISCHARGING -> R.string.state_discharging
    ChargingState.FULL -> R.string.state_full
    ChargingState.NOT_CHARGING -> R.string.state_not_charging
    ChargingState.UNKNOWN -> R.string.state_unknown
}

fun ChargingState.color(p: Palette): Color = when (this) {
    ChargingState.CHARGING, ChargingState.FAST_CHARGING, ChargingState.WIRELESS_CHARGING -> p.charge
    ChargingState.SLOW_CHARGING, ChargingState.NOT_CHARGING -> p.warm
    ChargingState.DISCHARGING -> p.discharge
    ChargingState.FULL -> p.normal
    ChargingState.UNKNOWN -> p.textTertiary
}

val ChargingState.isCharging: Boolean
    get() = this == ChargingState.CHARGING || this == ChargingState.FAST_CHARGING || this == ChargingState.SLOW_CHARGING || this == ChargingState.WIRELESS_CHARGING

fun ClassificationReason.label(): Int = when (this) {
    ClassificationReason.SYSTEM_STATUS -> R.string.reason_system
    ClassificationReason.OEM_FAST_CHARGE_FLAG -> R.string.reason_oem_flag
    ClassificationReason.NEGOTIATED_HIGH_VOLTAGE -> R.string.reason_negotiated
    ClassificationReason.ABOVE_USB_C_DEFAULT_CEILING -> R.string.reason_above_usbc
    ClassificationReason.BELOW_USB_DEFAULT_PORT -> R.string.reason_below_usb
    ClassificationReason.BELOW_DEVICE_TYPICAL -> R.string.reason_below_typical
    ClassificationReason.WIRELESS_SOURCE -> R.string.reason_wireless
    ClassificationReason.INSUFFICIENT_DATA -> R.string.reason_insufficient
}

fun PowerSource.label(): Int = when (this) {
    PowerSource.AC -> R.string.source_ac
    PowerSource.USB -> R.string.source_usb
    PowerSource.WIRELESS -> R.string.source_wireless
    PowerSource.DOCK -> R.string.source_dock
    PowerSource.NONE -> R.string.source_none
    PowerSource.UNKNOWN -> R.string.source_unknown
}

fun SystemBatteryHealth.label(): Int = when (this) {
    SystemBatteryHealth.GOOD -> R.string.health_good
    SystemBatteryHealth.OVERHEAT -> R.string.health_overheat
    SystemBatteryHealth.DEAD -> R.string.health_dead
    SystemBatteryHealth.OVER_VOLTAGE -> R.string.health_over_voltage
    SystemBatteryHealth.UNSPECIFIED_FAILURE -> R.string.health_failure
    SystemBatteryHealth.COLD -> R.string.health_cold
    SystemBatteryHealth.UNKNOWN -> R.string.health_unknown
}
