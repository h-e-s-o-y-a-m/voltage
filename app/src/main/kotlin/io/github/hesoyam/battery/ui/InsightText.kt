package io.github.hesoyam.battery.ui

import android.content.Context
import io.github.hesoyam.battery.R
import io.github.hesoyam.battery.domain.insight.Insight
import io.github.hesoyam.battery.domain.insight.InsightType
import kotlin.math.abs
import kotlin.math.roundToInt

data class InsightText(val title: String, val body: String)

fun Context.text(insight: Insight): InsightText {
    fun v(key: String) = insight.values[key] ?: 0.0
    fun i(key: String) = v(key).roundToInt().toString()
    fun d1(key: String) = Fmt.d(v(key), 1)
    return when (insight.type) {
        InsightType.THERMAL_SLOWDOWN -> InsightText(getString(R.string.ins_thermal_title), getString(R.string.ins_thermal_body, i("dropPercent"), d1("tempRiseC"), d1("tempC")))
        InsightType.HIGH_LEVEL_TAPER -> InsightText(getString(R.string.ins_taper_title), getString(R.string.ins_taper_body, i("level")))
        InsightType.SLOWER_THAN_USUAL -> InsightText(getString(R.string.ins_slower_title, i("percent")), getString(R.string.ins_slower_body))
        InsightType.FASTER_THAN_USUAL -> InsightText(getString(R.string.ins_faster_title, i("percent")), getString(R.string.ins_faster_body))
        InsightType.CHARGER_PEAK -> InsightText(getString(R.string.ins_peak_title, Fmt.watts(v("watts"))), getString(R.string.ins_peak_body))
        InsightType.TEMPERATURE_RISING -> InsightText(getString(R.string.ins_temp_rise_title, d1("riseC"), i("minutes")), getString(R.string.ins_temp_rise_body))
        InsightType.DISCHARGING_WHILE_PLUGGED -> InsightText(getString(R.string.ins_discharge_plugged_title), getString(R.string.ins_discharge_plugged_body, Fmt.ma(abs(v("currentMa")).roundToInt())))
        InsightType.SLOW_TOP_OFF -> InsightText(getString(R.string.ins_slow_top_title), getString(R.string.ins_slow_top_body, i("shareTopPercent")))
        InsightType.LONG_FULL_HOLD -> InsightText(getString(R.string.ins_full_hold_title), getString(R.string.ins_full_hold_body, d1("hoursPerSession")))
        InsightType.HOT_CHARGING_HISTORY -> InsightText(getString(R.string.ins_hot_title, d1("hours"), i("thresholdC")), getString(R.string.ins_hot_body))
        InsightType.NEED_MORE_HISTORY -> InsightText(getString(R.string.ins_need_history_title), getString(R.string.ins_need_history_body, i("have"), i("need")))
    }
}
