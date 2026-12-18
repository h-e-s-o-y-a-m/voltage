package io.github.hesoyam.battery.privileged

import java.io.File
import kotlin.system.exitProcess

/**
 * Shizuku user service. Executed by Shizuku in a separate process under the shell uid, which
 * SELinux allows to read /sys/class/power_supply on most devices. It only reads a whitelist of
 * files and never writes anything (writing e.g. charge-control nodes could affect the device).
 */
class PrivilegedReaderService : IPrivilegedReader.Stub() {

    override fun destroy() {
        exitProcess(0)
    }

    override fun readPowerSupply(): String {
        val root = File(ROOT)
        val supplies = root.listFiles()?.sortedBy { it.name } ?: return ""
        val sb = StringBuilder()
        for (supply in supplies) {
            for (name in FILES) {
                val f = File(supply, name)
                val value = runCatching { if (f.canRead()) f.readText().trim().take(MAX_LEN) else null }.getOrNull() ?: continue
                if (value.isEmpty() || value.contains('\n')) continue
                sb.append(supply.name).append('/').append(name).append('=').append(value).append('\n')
            }
        }
        return sb.toString()
    }

    companion object {
        const val ROOT = "/sys/class/power_supply"
        private const val MAX_LEN = 64

        /** Read-only, informational nodes. Names follow the Linux power_supply class ABI plus known vendor names. */
        val FILES = listOf(
            "type", "online", "status", "present", "voltage_now", "current_now", "current_max", "voltage_max",
            "input_current_limit", "input_voltage_limit", "input_current_now", "input_voltage_now", "power_now",
            "charge_full", "charge_full_design", "charge_counter", "cycle_count", "temp", "capacity",
            "usb_type", "real_type", "charge_type", "pd_active", "fcp_status", "scp_status",
        )
    }
}
