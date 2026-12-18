package io.github.hesoyam.battery.domain.power

import io.github.hesoyam.battery.model.BatterySnapshot
import io.github.hesoyam.battery.model.ChargeStatus
import io.github.hesoyam.battery.model.ChargingClassification
import io.github.hesoyam.battery.model.ChargingState
import io.github.hesoyam.battery.model.ClassificationReason
import io.github.hesoyam.battery.model.Confidence
import io.github.hesoyam.battery.model.PowerSource

/**
 * Derives the user-facing charging state.
 *
 * Fast / slow charging is never decided by an arbitrary power threshold. The rules, in order:
 * 1. An OEM fast-charge flag → FAST, confirmed.
 * 2. The charger advertises > 5.5 V (`max_charging_voltage`) → FAST, estimated. Plain USB is 5 V;
 *    higher voltage only happens after a USB PD / QC / proprietary negotiation.
 * 3. Battery-side power > 15 W → FAST, estimated. 15 W (5 V × 3 A) is the most a USB-C source can
 *    deliver without negotiating a fast-charging protocol, and the battery receives less than
 *    the input, so exceeding it at the battery proves a negotiated protocol.
 * 4. Below 80 % on USB with ≤ 2.5 W at the battery → SLOW, estimated (USB 2.0 port level).
 * 5. Below 80 % and < 50 % of this device's own typical power for the same level band
 *    (learned from history) → SLOW, possible.
 * Otherwise CHARGING. Above 80 % power naturally tapers, so slow-charging is not reported there.
 */
object ChargingClassifier {
    const val NEGOTIATED_VOLTAGE_MV = 5_500
    const val USB_C_DEFAULT_CEILING_W = 15.0
    const val USB_DEFAULT_PORT_W = 2.5
    const val TAPER_START_LEVEL = 80
    const val TYPICAL_RATIO_SLOW = 0.5

    fun classify(snapshot: BatterySnapshot, typicalPowerAtLevelW: Double? = null): ChargingClassification {
        val level = snapshot.levelPercent.value
        return when (snapshot.status) {
            ChargeStatus.FULL -> ChargingClassification(ChargingState.FULL, ClassificationReason.SYSTEM_STATUS, Confidence.CONFIRMED)
            ChargeStatus.DISCHARGING -> ChargingClassification(ChargingState.DISCHARGING, ClassificationReason.SYSTEM_STATUS, Confidence.CONFIRMED)
            ChargeStatus.NOT_CHARGING -> ChargingClassification(ChargingState.NOT_CHARGING, ClassificationReason.SYSTEM_STATUS, Confidence.CONFIRMED)
            ChargeStatus.UNKNOWN -> if (snapshot.isPlugged) {
                charging(snapshot, level, typicalPowerAtLevelW)
            } else {
                ChargingClassification(ChargingState.UNKNOWN, ClassificationReason.INSUFFICIENT_DATA, Confidence.UNKNOWN)
            }
            ChargeStatus.CHARGING -> charging(snapshot, level, typicalPowerAtLevelW)
        }
    }

    private fun charging(snapshot: BatterySnapshot, level: Int?, typical: Double?): ChargingClassification {
        if (snapshot.powerSource == PowerSource.WIRELESS) {
            return ChargingClassification(ChargingState.WIRELESS_CHARGING, ClassificationReason.WIRELESS_SOURCE, Confidence.CONFIRMED)
        }
        if (snapshot.oemFastCharge.value == true) {
            return ChargingClassification(ChargingState.FAST_CHARGING, ClassificationReason.OEM_FAST_CHARGE_FLAG, Confidence.CONFIRMED)
        }
        val maxV = snapshot.chargerMaxVoltageMv.value
        if (maxV != null && maxV > NEGOTIATED_VOLTAGE_MV) {
            return ChargingClassification(ChargingState.FAST_CHARGING, ClassificationReason.NEGOTIATED_HIGH_VOLTAGE, Confidence.ESTIMATED)
        }
        val power = snapshot.batteryPowerW.value
        if (power != null && power > USB_C_DEFAULT_CEILING_W) {
            return ChargingClassification(ChargingState.FAST_CHARGING, ClassificationReason.ABOVE_USB_C_DEFAULT_CEILING, Confidence.ESTIMATED)
        }
        if (power != null && level != null && level < TAPER_START_LEVEL) {
            if (snapshot.powerSource == PowerSource.USB && power in 0.0..USB_DEFAULT_PORT_W) {
                return ChargingClassification(ChargingState.SLOW_CHARGING, ClassificationReason.BELOW_USB_DEFAULT_PORT, Confidence.ESTIMATED)
            }
            if (typical != null && typical > 0 && power < typical * TYPICAL_RATIO_SLOW) {
                return ChargingClassification(ChargingState.SLOW_CHARGING, ClassificationReason.BELOW_DEVICE_TYPICAL, Confidence.POSSIBLE)
            }
        }
        return ChargingClassification(ChargingState.CHARGING, ClassificationReason.SYSTEM_STATUS, Confidence.CONFIRMED)
    }
}
