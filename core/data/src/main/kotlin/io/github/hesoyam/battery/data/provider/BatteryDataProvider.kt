package io.github.hesoyam.battery.data.provider

import io.github.hesoyam.battery.data.capabilities.CapabilityRepository
import io.github.hesoyam.battery.data.external.ExternalMeterRegistry
import io.github.hesoyam.battery.data.external.InputReading
import io.github.hesoyam.battery.data.platform.BatteryReader
import io.github.hesoyam.battery.data.platform.RawBatteryReading
import io.github.hesoyam.battery.data.settings.SettingsRepository
import io.github.hesoyam.battery.data.settings.SignOverride
import io.github.hesoyam.battery.domain.power.PowerMath
import io.github.hesoyam.battery.model.Availability
import io.github.hesoyam.battery.model.BatterySample
import io.github.hesoyam.battery.model.BatterySnapshot
import io.github.hesoyam.battery.model.ChargeStatus
import io.github.hesoyam.battery.model.Confidence
import io.github.hesoyam.battery.model.CurrentSign
import io.github.hesoyam.battery.model.DataSource
import io.github.hesoyam.battery.model.InputPower
import io.github.hesoyam.battery.model.MeasureUnit
import io.github.hesoyam.battery.model.Measurement
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.channelFlow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.launch
import javax.inject.Inject
import javax.inject.Singleton

/** A normalized snapshot plus the raw reading it came from (Charging Lab shows both). */
data class BatteryReading(val snapshot: BatterySnapshot, val raw: RawBatteryReading)

/**
 * Single entry point for battery telemetry. Combines the per-metric providers, device capability
 * knowledge, user overrides (dual-cell scale, sign override) and an optional external meter into
 * vendor-independent [BatterySnapshot]s. It polls only while a collector is active.
 */
@Singleton
class BatteryDataProvider @Inject constructor(
    private val reader: BatteryReader,
    private val capabilities: CapabilityRepository,
    private val settings: SettingsRepository,
    private val meters: ExternalMeterRegistry,
) {
    private val status: BatteryStatusProvider = SystemProviders
    private val current: BatteryCurrentProvider = SystemProviders
    private val voltage: BatteryVoltageProvider = SystemProviders
    private val temperature: BatteryTemperatureProvider = SystemProviders
    private val capacity: BatteryCapacityProvider = SystemProviders
    private val source: ChargingSourceProvider = SystemProviders
    private val health: BatteryHealthProvider = SystemProviders

    @Volatile private var lastInput: InputReading? = null

    suspend fun read(): BatteryReading? {
        capabilities.ensureLoaded()
        val raw = reader.read() ?: return null
        capabilities.learn(raw)
        return BatteryReading(map(raw, context()), raw)
    }

    /**
     * Emits a reading every [intervalMs] and on every battery broadcast, for as long as it is
     * collected. Cancel collection to stop all work.
     */
    fun readings(intervalMs: Long): Flow<BatteryReading> = channelFlow {
        capabilities.ensureLoaded()
        launch { reader.changes().collect { intent -> emitReading(reader.fromIntent(intent)) } }
        launch { meters.readings().collect { lastInput = it } }
        while (true) {
            reader.read()?.let { emitReading(it) }
            delay(intervalMs)
        }
    }.flowOn(Dispatchers.Default)

    private suspend fun kotlinx.coroutines.channels.ProducerScope<BatteryReading>.emitReading(raw: RawBatteryReading) {
        capabilities.learn(raw)
        send(BatteryReading(map(raw, context()), raw))
    }

    private suspend fun context(): NormalizationContext {
        val caps = capabilities.capabilities.value
        val s = settings.current()
        val (sign, signConfidence) = when (s.signOverride) {
            SignOverride.AUTO -> (if (caps.currentSign == CurrentSign.UNKNOWN) CurrentSign.STANDARD else caps.currentSign) to caps.currentSignConfidence
            SignOverride.STANDARD -> CurrentSign.STANDARD to Confidence.CONFIRMED
            SignOverride.INVERTED -> CurrentSign.INVERTED to Confidence.CONFIRMED
        }
        return NormalizationContext(caps, caps.currentUnit, sign, s.currentScale, signConfidence)
    }

    fun map(raw: RawBatteryReading, ctx: NormalizationContext): BatterySnapshot {
        val ts = raw.timestamp
        val st = status.status(raw)
        val src = source.source(raw)
        val mv = voltage.batteryVoltage(raw)
        val ma = current.currentNow(raw, ctx)
        val power = batteryPower(mv, ma, ts)
        val remaining = raw.chargeTimeRemainingMs
        return BatterySnapshot(
            timestamp = ts,
            levelPercent = status.level(raw),
            status = st,
            powerSource = src,
            systemHealth = health.systemHealth(raw),
            technology = health.technology(raw),
            batteryVoltageMv = mv,
            batteryCurrentMa = ma,
            batteryCurrentAverageMa = current.currentAverage(raw, ctx),
            batteryPowerW = power,
            temperatureC = temperature.temperature(raw),
            chargeCounterMah = capacity.chargeCounter(raw, ctx),
            energyCounterWh = capacity.energyCounter(raw),
            cycleCount = health.cycleCount(raw),
            systemChargeTimeRemainingMs = when {
                st != ChargeStatus.CHARGING -> Measurement.missing(MeasureUnit.MILLISECONDS, ts, DataSource.BATTERY_MANAGER, Availability.NOT_APPLICABLE)
                remaining > 0 -> Measurement.available(remaining, MeasureUnit.MILLISECONDS, ts, DataSource.BATTERY_MANAGER)
                else -> Measurement.missing(MeasureUnit.MILLISECONDS, ts, DataSource.BATTERY_MANAGER, Availability.COLLECTING)
            },
            chargerMaxCurrentMa = source.chargerMaxCurrent(raw),
            chargerMaxVoltageMv = source.chargerMaxVoltage(raw),
            oemFastCharge = capabilities.oemAdapter.fastChargeFlag(raw)
                ?.let { Measurement.available(it, MeasureUnit.NONE, ts, DataSource.OEM_INTERFACE) }
                ?: Measurement.missing(MeasureUnit.NONE, ts, DataSource.OEM_INTERFACE),
            input = inputPower(ts),
        )
    }

    /** Battery-side power P = U × I. Never labelled as charger input power. */
    private fun batteryPower(mv: Measurement<Int>, ma: Measurement<Int>, ts: Long): Measurement<Double> {
        val w = PowerMath.powerWOrNull(mv.value, ma.value)
            ?: return Measurement.missing(MeasureUnit.WATT, ts, DataSource.CALCULATED, if (!ma.isAvailable) ma.availability else mv.availability)
        val confidence = if (mv.confidence == Confidence.CONFIRMED && ma.confidence == Confidence.CONFIRMED) Confidence.CONFIRMED else Confidence.ESTIMATED
        return Measurement.available(w, MeasureUnit.WATT, ts, DataSource.CALCULATED, confidence)
    }

    private fun inputPower(ts: Long): InputPower {
        val r = lastInput?.takeIf { ts - it.timestamp < 5_000 } ?: return InputPower.unavailable(ts)
        return InputPower(
            voltageMv = Measurement.available(r.voltageMv, MeasureUnit.MILLIVOLT, r.timestamp, DataSource.EXTERNAL_METER),
            currentMa = Measurement.available(r.currentMa, MeasureUnit.MILLIAMPERE, r.timestamp, DataSource.EXTERNAL_METER),
            powerW = Measurement.available(r.powerW ?: PowerMath.powerW(r.voltageMv, r.currentMa), MeasureUnit.WATT, r.timestamp, DataSource.EXTERNAL_METER),
        )
    }
}

fun BatteryReading.toSample(): BatterySample? = snapshot.toSample(raw.isInteractive)

fun BatterySnapshot.toSample(screenOn: Boolean?): BatterySample? {
    val level = levelPercent.value ?: return null
    return BatterySample(
        timestamp = timestamp,
        levelPercent = level,
        status = status,
        powerSource = powerSource,
        voltageMv = batteryVoltageMv.value,
        currentMa = batteryCurrentMa.value,
        powerW = batteryPowerW.value,
        temperatureC = temperatureC.value,
        chargeCounterMah = chargeCounterMah.value,
        screenOn = screenOn,
        inputVoltageMv = input.voltageMv.value,
        inputCurrentMa = input.currentMa.value,
        inputPowerW = input.powerW.value,
    )
}
