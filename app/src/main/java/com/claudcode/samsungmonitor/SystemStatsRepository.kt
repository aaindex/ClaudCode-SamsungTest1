package com.claudcode.samsungmonitor

import android.app.ActivityManager
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.net.TrafficStats
import android.os.BatteryManager
import android.os.Environment
import android.os.StatFs
import android.os.SystemClock
import java.io.File

/**
 * Per-core CPU stat. Android blocks apps from reading /proc/stat (since Android 8),
 * so per-core load is estimated from the current clock frequency relative to the
 * core's maximum frequency — the standard workaround for unprivileged apps.
 */
data class CoreStat(val index: Int, val curFreqKhz: Long, val maxFreqKhz: Long) {
    val loadFraction: Float
        get() = if (maxFreqKhz > 0) (curFreqKhz.toFloat() / maxFreqKhz).coerceIn(0f, 1f) else 0f
}

data class SystemStats(
    val cores: List<CoreStat>,
    val cpuOverall: Float,          // 0..1
    val ramUsedBytes: Long,
    val ramTotalBytes: Long,
    val storageUsedBytes: Long,
    val storageTotalBytes: Long,
    val batteryPercent: Int,
    val batteryTempC: Float,
    val isCharging: Boolean,
    val rxBytesPerSec: Long,
    val txBytesPerSec: Long,
    val uptimeMillis: Long
)

class SystemStatsRepository(private val context: Context) {

    private var lastRxBytes = TrafficStats.getTotalRxBytes()
    private var lastTxBytes = TrafficStats.getTotalTxBytes()
    private var lastSampleTime = SystemClock.elapsedRealtime()

    fun sample(): SystemStats {
        val cores = readCores()
        val overall = if (cores.isNotEmpty()) cores.map { it.loadFraction }.average().toFloat() else 0f

        // RAM
        val am = context.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
        val mem = ActivityManager.MemoryInfo().also { am.getMemoryInfo(it) }
        val ramUsed = mem.totalMem - mem.availMem

        // Storage (internal /data partition)
        val stat = StatFs(Environment.getDataDirectory().absolutePath)
        val storageTotal = stat.blockCountLong * stat.blockSizeLong
        val storageFree = stat.availableBlocksLong * stat.blockSizeLong

        // Battery (sticky broadcast — no permission required)
        val battery = context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        val level = battery?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
        val scale = battery?.getIntExtra(BatteryManager.EXTRA_SCALE, 100) ?: 100
        val percent = if (level >= 0 && scale > 0) level * 100 / scale else 0
        val tempTenths = battery?.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, 0) ?: 0
        val status = battery?.getIntExtra(BatteryManager.EXTRA_STATUS, -1) ?: -1
        val charging = status == BatteryManager.BATTERY_STATUS_CHARGING ||
                status == BatteryManager.BATTERY_STATUS_FULL

        // Network throughput since last sample
        val now = SystemClock.elapsedRealtime()
        val rx = TrafficStats.getTotalRxBytes()
        val tx = TrafficStats.getTotalTxBytes()
        val elapsedSec = ((now - lastSampleTime) / 1000.0).coerceAtLeast(0.001)
        val rxRate = ((rx - lastRxBytes) / elapsedSec).toLong().coerceAtLeast(0)
        val txRate = ((tx - lastTxBytes) / elapsedSec).toLong().coerceAtLeast(0)
        lastRxBytes = rx
        lastTxBytes = tx
        lastSampleTime = now

        return SystemStats(
            cores = cores,
            cpuOverall = overall,
            ramUsedBytes = ramUsed,
            ramTotalBytes = mem.totalMem,
            storageUsedBytes = storageTotal - storageFree,
            storageTotalBytes = storageTotal,
            batteryPercent = percent,
            batteryTempC = tempTenths / 10f,
            isCharging = charging,
            rxBytesPerSec = rxRate,
            txBytesPerSec = txRate,
            uptimeMillis = SystemClock.elapsedRealtime()
        )
    }

    private fun readCores(): List<CoreStat> {
        val cpuDir = File("/sys/devices/system/cpu")
        val coreDirs = cpuDir.listFiles { f -> f.isDirectory && f.name.matches(Regex("cpu\\d+")) }
            ?.sortedBy { it.name.removePrefix("cpu").toInt() }
            ?: return emptyList()

        return coreDirs.map { dir ->
            val idx = dir.name.removePrefix("cpu").toInt()
            val cur = readLongFile(File(dir, "cpufreq/scaling_cur_freq"))
            val max = readLongFile(File(dir, "cpufreq/cpuinfo_max_freq"))
            CoreStat(idx, cur, max)
        }
    }

    private fun readLongFile(file: File): Long = try {
        file.readText().trim().toLong()
    } catch (_: Exception) {
        0L
    }
}
