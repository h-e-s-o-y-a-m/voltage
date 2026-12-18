package io.github.hesoyam.battery.domain

import io.github.hesoyam.battery.model.BatterySample
import io.github.hesoyam.battery.model.ChargeStatus
import io.github.hesoyam.battery.model.PowerSource

fun sample(
    t: Long,
    level: Int = 50,
    mv: Int? = 4000,
    ma: Int? = 2000,
    temp: Double? = 30.0,
    counter: Int? = null,
    status: ChargeStatus = ChargeStatus.CHARGING,
    source: PowerSource = PowerSource.AC,
) = BatterySample(
    timestamp = t,
    levelPercent = level,
    status = status,
    powerSource = source,
    voltageMv = mv,
    currentMa = ma,
    powerW = if (mv != null && ma != null) mv * ma / 1_000_000.0 else null,
    temperatureC = temp,
    chargeCounterMah = counter,
    screenOn = false,
)
