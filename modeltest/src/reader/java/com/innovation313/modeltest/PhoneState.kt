package com.innovation313.modeltest

import android.app.ActivityManager
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import android.os.PowerManager
import java.io.File

/** What the phone says about its own memory and heat. Read off the screen's thread; nothing here is kept or sent. */
class PhoneState(private val context: Context) {
    private val memory get() = ActivityManager.MemoryInfo().also { context.getSystemService(ActivityManager::class.java).getMemoryInfo(it) }

    val totalMb: Long get() = memory.totalMem / MB
    val freeMb: Long get() = memory.availMem / MB

    /** Null when the phone can try this file, else how much more memory is wanted: free now and needed, in MB. */
    fun tooSmallFor(fileBytes: Long, workingMb: Long = WORKING_MB): Pair<Long, Long>? {
        val m = memory
        val need = fileBytes / MB + workingMb
        val low = context.getSystemService(ActivityManager::class.java).isLowRamDevice || m.totalMem / MB < MIN_TOTAL_MB
        return if (low || m.availMem / MB < need) m.availMem / MB to need else null
    }

    /** The most memory this app has held at once since it started, in MB (the kernel's own high-water mark). */
    val peakMb: Long? get() = runCatching {
        File("/proc/self/status").readLines().first { it.startsWith("VmHWM:") }.filter { it.isDigit() }.toLong() / 1024
    }.getOrNull()

    /** The phone's own word for how hot it is. */
    val heat: String get() =
        Heat.NAMES.getOrElse(context.getSystemService(PowerManager::class.java).currentThermalStatus) { "not readable" }

    val batteryC: Double? get() =
        context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
            ?.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, 0)?.takeIf { it > 0 }?.div(10.0)

    companion object {
        const val MB = 1024L * 1024L
        /** The owner's floor (19 Dec 2026) is a 3 GB phone; such a phone reports a little under 3 GB. */
        const val MIN_TOTAL_MB = 2600L
        /** Beyond the file: the kept text, the working space and the app itself (measured on a computer, wp22 report). */
        const val WORKING_MB = 600L
    }
}

/** Android's words for how hot the phone is, by PowerManager's own numbers. */
object Heat {
    val NAMES = listOf("none", "light", "moderate", "severe", "critical", "emergency", "shutdown")
    val TOO_HOT = NAMES.drop(3).toSet()
}
