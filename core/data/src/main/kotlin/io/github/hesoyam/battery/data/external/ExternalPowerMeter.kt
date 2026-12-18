package io.github.hesoyam.battery.data.external

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.emptyFlow
import javax.inject.Inject
import javax.inject.Singleton

/** One reading from a USB-C power meter placed between charger and phone (charger-input side). */
data class InputReading(val timestamp: Long, val voltageMv: Int, val currentMa: Int, val powerW: Double?)

/**
 * Extension point for external USB-C testers (Bluetooth / USB meters). A driver implements this
 * interface; its readings fill [io.github.hesoyam.battery.model.InputPower] so input power can be
 * compared with battery-side power (charging efficiency). No driver ships yet.
 */
interface ExternalPowerMeter {
    val id: String
    val displayName: String
    val state: StateFlow<ConnectionState>
    fun readings(): Flow<InputReading>
    suspend fun connect()
    suspend fun disconnect()

    enum class ConnectionState { DISCONNECTED, CONNECTING, CONNECTED, ERROR }
}

/** Holds the active meter, if any. The rest of the app reads input values only from here. */
@Singleton
class ExternalMeterRegistry @Inject constructor() {
    private val _active = MutableStateFlow<ExternalPowerMeter?>(null)
    val active: StateFlow<ExternalPowerMeter?> = _active

    /** Drivers available in this build. Empty until a driver is implemented. */
    val drivers: List<ExternalPowerMeter> = emptyList()

    fun select(meter: ExternalPowerMeter?) {
        _active.value = meter
    }

    fun readings(): Flow<InputReading> = _active.value?.readings() ?: emptyFlow()
}
