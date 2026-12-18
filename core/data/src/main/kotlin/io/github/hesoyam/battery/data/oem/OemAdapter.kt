package io.github.hesoyam.battery.data.oem

import android.content.ComponentName
import android.content.Intent
import io.github.hesoyam.battery.data.platform.RawBatteryReading

/**
 * Vendor-specific knowledge, isolated from the core pipeline. An adapter only encodes behaviour
 * backed by a source (see `docs/research/oem-notes.md`); everything else is detected at runtime by
 * the capability probe. Adapters never change values silently: hints are shown to the user.
 */
interface OemAdapter {
    val id: String

    /** Display name of the vendor family. */
    val vendor: String

    fun matches(manufacturer: String, brand: String): Boolean

    /** Vendor screens where the user can allow background work, tried in order. */
    fun backgroundSettingsIntents(): List<Intent> = emptyList()

    /** True if this vendor ships dual-cell phones where I × V reads about half the real power. */
    val mayHaveDualCellPacks: Boolean get() = false

    /** True if the vendor is known for aggressive background killing (dontkillmyapp.com). */
    val aggressiveBackgroundLimits: Boolean get() = false

    /** OEM fast-charge flag, if the vendor exposes one through broadcast extras. Null = unknown. */
    fun fastChargeFlag(raw: RawBatteryReading): Boolean? = null

    /** Privileged (shell) sysfs paths worth showing in Charging Lab for this vendor. */
    fun privilegedPaths(): List<String> = emptyList()
}

internal fun component(pkg: String, cls: String): Intent =
    Intent().setComponent(ComponentName(pkg, cls)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)

object GenericAdapter : OemAdapter {
    override val id = "generic"
    override val vendor = "Android"
    override fun matches(manufacturer: String, brand: String) = true
}

object PixelAdapter : OemAdapter {
    override val id = "google"
    override val vendor = "Google Pixel"
    override fun matches(manufacturer: String, brand: String) = manufacturer.equals("google", true)
}

object SamsungAdapter : OemAdapter {
    override val id = "samsung"
    override val vendor = "Samsung"
    override val aggressiveBackgroundLimits = true
    override fun matches(manufacturer: String, brand: String) = manufacturer.equals("samsung", true)
    override fun backgroundSettingsIntents() = listOf(
        component("com.samsung.android.lool", "com.samsung.android.sm.battery.ui.BatteryActivity"),
        component("com.samsung.android.lool", "com.samsung.android.sm.ui.battery.BatteryActivity"),
    )
}

object XiaomiAdapter : OemAdapter {
    override val id = "xiaomi"
    override val vendor = "Xiaomi / Redmi / POCO"
    override val aggressiveBackgroundLimits = true
    override fun matches(manufacturer: String, brand: String) =
        manufacturer.equals("xiaomi", true) || brand.equals("redmi", true) || brand.equals("poco", true)
    override fun backgroundSettingsIntents() = listOf(
        component("com.miui.securitycenter", "com.miui.permcenter.autostart.AutoStartManagementActivity"),
        component("com.miui.powerkeeper", "com.miui.powerkeeper.ui.HiddenAppsConfigActivity"),
    )
}

/** OnePlus, OPPO and realme share ColorOS / OxygenOS internals (OPlus). */
object OplusAdapter : OemAdapter {
    override val id = "oplus"
    override val vendor = "OnePlus / OPPO / realme"
    override val aggressiveBackgroundLimits = true
    override val mayHaveDualCellPacks = true
    override fun matches(manufacturer: String, brand: String) =
        listOf("oneplus", "oppo", "realme").any { manufacturer.equals(it, true) || brand.equals(it, true) }
    override fun backgroundSettingsIntents() = listOf(
        component("com.coloros.safecenter", "com.coloros.safecenter.permission.startup.StartupAppListActivity"),
        component("com.oplus.battery", "com.oplus.powermanager.fuelgaue.PowerUsageModelActivity"),
    )
}

object VivoAdapter : OemAdapter {
    override val id = "vivo"
    override val vendor = "vivo / iQOO"
    override val aggressiveBackgroundLimits = true
    override fun matches(manufacturer: String, brand: String) = manufacturer.equals("vivo", true) || brand.equals("iqoo", true)
    override fun backgroundSettingsIntents() = listOf(
        component("com.vivo.permissionmanager", "com.vivo.permissionmanager.activity.BgStartUpManagerActivity"),
        component("com.iqoo.secure", "com.iqoo.secure.ui.phoneoptimize.BgStartUpManager"),
    )
}

/** Honor (MagicOS). Background guidance follows Huawei's, as Honor inherited its system manager. */
object HonorAdapter : OemAdapter {
    override val id = "honor"
    override val vendor = "Honor"
    override val aggressiveBackgroundLimits = true
    override fun matches(manufacturer: String, brand: String) = manufacturer.equals("honor", true) || brand.equals("honor", true)
    override fun backgroundSettingsIntents() = listOf(
        component("com.hihonor.systemmanager", "com.hihonor.systemmanager.startupmgr.ui.StartupNormalAppListActivity"),
        component("com.hihonor.systemmanager", "com.hihonor.systemmanager.appcontrol.activity.StartupAppControlActivity"),
        component("com.hihonor.systemmanager", "com.hihonor.systemmanager.power.ui.HwPowerManagerActivity"),
    )
    override fun privilegedPaths() = HUAWEI_FAMILY_PATHS
}

object HuaweiAdapter : OemAdapter {
    override val id = "huawei"
    override val vendor = "Huawei"
    override val aggressiveBackgroundLimits = true
    override fun matches(manufacturer: String, brand: String) = manufacturer.equals("huawei", true)
    override fun backgroundSettingsIntents() = listOf(
        component("com.huawei.systemmanager", "com.huawei.systemmanager.startupmgr.ui.StartupNormalAppListActivity"),
        component("com.huawei.systemmanager", "com.huawei.systemmanager.appcontrol.activity.StartupAppControlActivity"),
        component("com.huawei.systemmanager", "com.huawei.systemmanager.power.ui.HwPowerManagerActivity"),
    )
    override fun privilegedPaths() = HUAWEI_FAMILY_PATHS
}

/** Field names seen in other apps for Huawei devices; meaning is undocumented, shown raw only. */
private val HUAWEI_FAMILY_PATHS = listOf(
    "/sys/class/power_supply/battery/fcp_status",
    "/sys/class/power_supply/battery/scp_status",
    "/sys/class/hw_power/soh/soh_data",
)

object OemAdapters {
    /** Order matters: specific adapters first, generic last. */
    val all: List<OemAdapter> = listOf(PixelAdapter, SamsungAdapter, XiaomiAdapter, OplusAdapter, VivoAdapter, HonorAdapter, HuaweiAdapter, GenericAdapter)

    fun forDevice(manufacturer: String, brand: String): OemAdapter = all.first { it.matches(manufacturer, brand) }

    fun byId(id: String): OemAdapter = all.firstOrNull { it.id == id } ?: GenericAdapter
}
