package io.github.hesoyam.battery.data.platform

import android.annotation.SuppressLint
import android.content.Context
import android.content.res.Resources
import android.content.res.XmlResourceParser
import dagger.hilt.android.qualifiers.ApplicationContext
import io.github.hesoyam.battery.model.DataSource
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Reads the manufacturer's declared battery capacity from the framework power profile
 * (`frameworks/base/core/res/res/xml/power_profile.xml`, overlaid by the OEM). This is the value
 * the OEM put into the system image; it usually equals the rated capacity but can be wrong or a
 * placeholder (AOSP default 1000 mAh), so values below 1000 mAh are rejected.
 */
@Singleton
class DesignCapacityReader @Inject constructor(@param:ApplicationContext private val context: Context) {

    data class Result(val mah: Int, val source: DataSource)

    fun read(): Result? = fromPowerProfileXml() ?: fromPowerProfileClass()

    @SuppressLint("DiscouragedApi")
    private fun fromPowerProfileXml(): Result? = runCatching {
        val res = Resources.getSystem()
        val id = res.getIdentifier("power_profile", "xml", "android")
        if (id == 0) return null
        res.getXml(id).use { parser -> parseCapacity(parser) }?.let { Result(it, DataSource.SYSTEM_RESOURCES) }
    }.getOrNull()

    private fun parseCapacity(parser: XmlResourceParser): Int? {
        var event = parser.eventType
        while (event != XmlResourceParser.END_DOCUMENT) {
            if (event == XmlResourceParser.START_TAG && parser.name == "item" && parser.getAttributeValue(null, "name") == "battery.capacity") {
                parser.next()
                return parser.text?.trim()?.toDoubleOrNull()?.toInt()?.takeIf { it >= MIN_PLAUSIBLE }
            }
            event = parser.next()
        }
        return null
    }

    /** Fallback through the internal PowerProfile class (may be blocked by hidden-API policy). */
    @SuppressLint("PrivateApi")
    private fun fromPowerProfileClass(): Result? = runCatching {
        val cls = Class.forName("com.android.internal.os.PowerProfile")
        val profile = cls.getConstructor(Context::class.java).newInstance(context)
        val value = cls.getMethod("getBatteryCapacity").invoke(profile) as Double
        value.toInt().takeIf { it >= MIN_PLAUSIBLE }?.let { Result(it, DataSource.SYSTEM_RESOURCES) }
    }.getOrNull()

    private companion object {
        const val MIN_PLAUSIBLE = 1001
    }
}
