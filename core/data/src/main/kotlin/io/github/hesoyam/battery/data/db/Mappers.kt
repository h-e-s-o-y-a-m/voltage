package io.github.hesoyam.battery.data.db

import io.github.hesoyam.battery.model.BatterySample
import io.github.hesoyam.battery.model.CapacityEstimate
import io.github.hesoyam.battery.model.CapacityMethod
import io.github.hesoyam.battery.model.ChargeStatus
import io.github.hesoyam.battery.model.ChargerProfile
import io.github.hesoyam.battery.model.ChargingSession
import io.github.hesoyam.battery.model.PowerSource
import io.github.hesoyam.battery.model.RecordingQuality
import io.github.hesoyam.battery.model.SessionStats

private inline fun <reified E : Enum<E>> enumOr(value: String, default: E): E =
    runCatching { enumValueOf<E>(value) }.getOrDefault(default)

fun SessionEntity.toModel() = ChargingSession(
    id = id,
    startTime = startTime,
    endTime = endTime,
    powerSource = enumOr(powerSource, PowerSource.UNKNOWN),
    quality = enumOr(quality, RecordingQuality.BASIC),
    chargerProfileId = chargerProfileId,
    stats = SessionStats(
        durationMs = (endTime ?: System.currentTimeMillis()) - startTime,
        startLevel = startLevel,
        endLevel = endLevel,
        avgPowerW = avgPowerW,
        maxPowerW = maxPowerW,
        minPowerW = minPowerW,
        avgTempC = avgTempC,
        maxTempC = maxTempC,
        energyWh = energyWh,
        chargeMah = chargeMah,
        avgRatePercentPerHour = ratePctPerHour,
        timeAboveTempThresholdMs = timeAboveTempMs,
        timeAtFullMs = timeAtFullMs,
        sampleCount = sampleCount,
        longestGapMs = longestGapMs,
    ),
    note = note,
)

fun SampleEntity.toModel() = BatterySample(
    timestamp = timestamp,
    levelPercent = level,
    status = enumOr(status, ChargeStatus.UNKNOWN),
    powerSource = enumOr(powerSource, PowerSource.UNKNOWN),
    voltageMv = voltageMv,
    currentMa = currentMa,
    powerW = powerW,
    temperatureC = temperatureC,
    chargeCounterMah = chargeCounterMah,
    screenOn = screenOn,
    inputVoltageMv = inputVoltageMv,
    inputCurrentMa = inputCurrentMa,
    inputPowerW = inputPowerW,
)

fun BatterySample.toEntity(sessionId: Long?) = SampleEntity(
    sessionId = sessionId,
    timestamp = timestamp,
    level = levelPercent,
    status = status.name,
    powerSource = powerSource.name,
    voltageMv = voltageMv,
    currentMa = currentMa,
    powerW = powerW,
    temperatureC = temperatureC,
    chargeCounterMah = chargeCounterMah,
    screenOn = screenOn,
    inputVoltageMv = inputVoltageMv,
    inputCurrentMa = inputCurrentMa,
    inputPowerW = inputPowerW,
)

fun CapacityEstimateEntity.toModel() = CapacityEstimate(
    timestamp = timestamp,
    sessionId = sessionId,
    capacityMah = capacityMah,
    method = enumOr(method, CapacityMethod.CURRENT_INTEGRATION),
    levelDelta = levelDelta,
    avgTempC = avgTempC,
    weight = weight,
)

fun CapacityEstimate.toEntity() = CapacityEstimateEntity(
    timestamp = timestamp,
    sessionId = sessionId,
    capacityMah = capacityMah,
    method = method.name,
    levelDelta = levelDelta,
    avgTempC = avgTempC,
    weight = weight,
)

fun ChargerProfileEntity.toModel() = ChargerProfile(id, name, createdAt)
