package com.example.media

import android.app.ActivityManager
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.media.MediaCodecInfo
import android.media.MediaCodecList
import android.media.MediaFormat
import android.os.BatteryManager
import android.os.Build
import android.os.PowerManager
import kotlin.math.roundToInt

/**
 * Universal hardware & thermal performance engine for Android 7.0+ (API 24–37+).
 * Works across ARM64, ARM32, x86_64, Android Go, budget, mid-range, and flagship devices
 * from Samsung, Xiaomi, Redmi, POCO, OPPO, vivo, realme, Infinix, Tecno, Pixel, Motorola,
 * ASUS, OnePlus, and Android tablets.
 */
enum class DevicePerformanceTier(
    val shortLabel: String,
    val title: String,
    val badgeColorHex: Long
) {
    LOW_END("HEMAT", "Mode Low-End / Android Go", 0xFFFFB703),
    MID_RANGE("MID", "Mode Mid-Range HD", 0xFF22E6FF),
    FLAGSHIP("PRO", "Mode Flagship Ultra", 0xFF28E09B)
}

enum class DeviceThermalLevel(val label: String, val shouldThrottle: Boolean) {
    NORMAL("Normal", false),
    WARM("Hangat", false),
    HOT("Panas (Adaptif)", true),
    CRITICAL("Sangat Panas", true)
}

data class HardwareCodecCapability(
    val codecName: String,
    val mimeType: String,
    val maxWidth: Int,
    val maxHeight: Int,
    val maxFps: Int,
    val isHardwareAccelerated: Boolean,
    val supports4K: Boolean
) {
    val summary: String
        get() = "${if (isHardwareAccelerated) "HW" else "SW"} ${maxWidth}×${maxHeight} • ${maxFps}fps"
}

data class DevicePerformanceReport(
    val tier: DevicePerformanceTier,
    val manufacturerModel: String,
    val androidVersionLabel: String,
    val primaryAbi: String,
    val isArm64: Boolean,
    val isLowRamDevice: Boolean,
    val totalRamMb: Long,
    val availableRamMb: Long,
    val cpuCores: Int,
    val batteryPercent: Int,
    val batteryTempC: Float,
    val isPowerSaveMode: Boolean,
    val thermalLevel: DeviceThermalLevel,
    val memoryPressure: Boolean,
    val h264Encoder: HardwareCodecCapability?,
    val hevcEncoder: HardwareCodecCapability?,
    /** Adaptive preview dimensions — NEVER downgrades user-chosen export resolution! */
    val maxPreviewLongEdge: Int,
    val enableHeavyRealtimeFx: Boolean,
    val recommendedAudioMaxSeconds: Int,
    val pitchAnalysisChunkSeconds: Int,
    val recommendedFps: Int,
    val supports4KExport: Boolean
) {
    val ramGbLabel: String
        get() = String.format(java.util.Locale.US, "%.1f GB", totalRamMb / 1024f)

    val freeRamGbLabel: String
        get() = String.format(java.util.Locale.US, "%.1f GB", availableRamMb / 1024f)

    val statusHint: String
        get() = when {
            thermalLevel.shouldThrottle ->
                "Suhu perangkat tinggi (${String.format(java.util.Locale.US, "%.1f", batteryTempC)}°C). Preview & analisis otomatis diringankan agar tetap stabil — kualitas ekspor tetap penuh."
            memoryPressure ->
                "RAM tersedia terbatas ($freeRamGbLabel). Pemrosesan audio/video dialihkan ke mode segmen hemat memori."
            isPowerSaveMode ->
                "Penghemat baterai aktif. Efek berat preview dibatasi untuk menghemat daya."
            tier == DevicePerformanceTier.LOW_END ->
                "Perangkat RAM rendah / Android Go terdeteksi. Preview hemat & analisis vokal per segmen ${pitchAnalysisChunkSeconds} dtk aktif otomatis."
            tier == DevicePerformanceTier.MID_RANGE ->
                "Optimal untuk preview HD, multi-track stabil, dan koreksi vokal presisi tinggi."
            else ->
                "Kemampuan flagship penuh: preview tajam, efek real-time penuh, dan akselerasi codec hardware aktif."
        }
}

object DevicePerformanceEngine {

    /**
     * Dynamically probes RAM, CPU, ABI, Android Go flag, battery temperature, thermal API,
     * power-save state, and MediaCodec hardware encoder capabilities.
     */
    fun inspect(context: Context): DevicePerformanceReport {
        val am = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
        val memInfo = ActivityManager.MemoryInfo()
        runCatching { am?.getMemoryInfo(memInfo) }

        val totalRamMb = if (memInfo.totalMem > 0L) memInfo.totalMem / (1024L * 1024L) else 4096L
        val availRamMb = if (memInfo.availMem > 0L) memInfo.availMem / (1024L * 1024L) else totalRamMb / 2
        val isLowRam = runCatching { am?.isLowRamDevice == true }.getOrDefault(false)
        val memoryPressure = memInfo.lowMemory || availRamMb < 450L || (availRamMb.toFloat() / totalRamMb.coerceAtLeast(1L)) < 0.14f

        val cpuCores = Runtime.getRuntime().availableProcessors().coerceAtLeast(1)
        val abis = Build.SUPPORTED_ABIS ?: emptyArray()
        val primaryAbi = abis.firstOrNull() ?: "armeabi-v7a"
        val isArm64 = abis.any { it.contains("arm64", ignoreCase = true) }

        val pm = context.getSystemService(Context.POWER_SERVICE) as? PowerManager
        val isPowerSave = runCatching { pm?.isPowerSaveMode == true }.getOrDefault(false)

        // Real battery level + temperature via sticky ACTION_BATTERY_CHANGED intent (zero permissions)
        val batteryIntent = runCatching {
            context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        }.getOrNull()
        val level = batteryIntent?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
        val scale = batteryIntent?.getIntExtra(BatteryManager.EXTRA_SCALE, 100) ?: 100
        val batteryPct = if (level >= 0 && scale > 0) ((level * 100f) / scale).roundToInt().coerceIn(0, 100) else 100
        val tempTenths = batteryIntent?.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, 300) ?: 300
        val tempC = (tempTenths / 10f).coerceIn(10f, 70f)

        val apiThermal = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            runCatching { pm?.currentThermalStatus ?: PowerManager.THERMAL_STATUS_NONE }
                .getOrDefault(PowerManager.THERMAL_STATUS_NONE)
        } else 0

        val thermalLevel = when {
            (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q && apiThermal >= PowerManager.THERMAL_STATUS_SEVERE) || tempC >= 44.5f ->
                DeviceThermalLevel.CRITICAL
            (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q && apiThermal >= PowerManager.THERMAL_STATUS_MODERATE) || tempC >= 40.5f ->
                DeviceThermalLevel.HOT
            (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q && apiThermal >= PowerManager.THERMAL_STATUS_LIGHT) || tempC >= 37.5f ->
                DeviceThermalLevel.WARM
            else -> DeviceThermalLevel.NORMAL
        }

        val h264Cap = probeVideoEncoder(MediaFormat.MIMETYPE_VIDEO_AVC)
        val hevcCap = probeVideoEncoder(MediaFormat.MIMETYPE_VIDEO_HEVC)

        val baseTier = when {
            isLowRam || totalRamMb <= 3300L || cpuCores <= 4 -> DevicePerformanceTier.LOW_END
            totalRamMb >= 7500L && cpuCores >= 8 && isArm64 -> DevicePerformanceTier.FLAGSHIP
            else -> DevicePerformanceTier.MID_RANGE
        }

        // Adapt runtime load when hot / low memory without changing hardware classification label
        val effectiveLoadLow = baseTier == DevicePerformanceTier.LOW_END || thermalLevel.shouldThrottle || memoryPressure || isPowerSave
        val maxPreviewLongEdge = when {
            thermalLevel == DeviceThermalLevel.CRITICAL || memoryPressure -> 640
            effectiveLoadLow -> 854
            baseTier == DevicePerformanceTier.MID_RANGE -> 1280
            else -> 1920
        }
        val audioMaxSec = when {
            baseTier == DevicePerformanceTier.LOW_END || memoryPressure -> 90
            baseTier == DevicePerformanceTier.MID_RANGE -> 180
            else -> 240
        }
        val chunkSec = when {
            thermalLevel == DeviceThermalLevel.CRITICAL || memoryPressure || totalRamMb <= 2600L -> 10
            baseTier == DevicePerformanceTier.LOW_END -> 14
            baseTier == DevicePerformanceTier.MID_RANGE -> 24
            else -> 40
        }
        val maxFpsCap = maxOf(h264Cap?.maxFps ?: 30, hevcCap?.maxFps ?: 30)
        val recFps = when {
            effectiveLoadLow -> 30
            baseTier == DevicePerformanceTier.FLAGSHIP && maxFpsCap >= 60 -> 60
            else -> 30
        }
        val supports4K = (h264Cap?.supports4K == true) || (hevcCap?.supports4K == true)

        val brand = Build.MANUFACTURER.orEmpty().replaceFirstChar { it.uppercase() }
        val model = Build.MODEL.orEmpty()
        val label = if (model.startsWith(brand, ignoreCase = true)) model else "$brand $model".trim()

        return DevicePerformanceReport(
            tier = baseTier,
            manufacturerModel = label.ifBlank { "Android Device" },
            androidVersionLabel = "Android ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})",
            primaryAbi = primaryAbi,
            isArm64 = isArm64,
            isLowRamDevice = isLowRam,
            totalRamMb = totalRamMb,
            availableRamMb = availRamMb,
            cpuCores = cpuCores,
            batteryPercent = batteryPct,
            batteryTempC = tempC,
            isPowerSaveMode = isPowerSave,
            thermalLevel = thermalLevel,
            memoryPressure = memoryPressure,
            h264Encoder = h264Cap,
            hevcEncoder = hevcCap,
            maxPreviewLongEdge = maxPreviewLongEdge,
            enableHeavyRealtimeFx = !effectiveLoadLow,
            recommendedAudioMaxSeconds = audioMaxSec,
            pitchAnalysisChunkSeconds = chunkSec,
            recommendedFps = recFps,
            supports4KExport = supports4K
        )
    }

    private fun probeVideoEncoder(mime: String): HardwareCodecCapability? = runCatching {
        val list = MediaCodecList(MediaCodecList.REGULAR_CODECS)
        var best: HardwareCodecCapability? = null
        for (info in list.codecInfos) {
            if (!info.isEncoder) continue
            if (info.supportedTypes.none { it.equals(mime, ignoreCase = true) }) continue
            val isHw = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                info.isHardwareAccelerated
            } else {
                val lower = info.name.lowercase()
                !lower.startsWith("omx.google.") && !lower.startsWith("c2.android.")
            }
            val caps = runCatching { info.getCapabilitiesForType(mime) }.getOrNull() ?: continue
            val vCaps = caps.videoCapabilities ?: continue
            val maxW = vCaps.supportedWidths.upper
            val maxH = vCaps.supportedHeights.upper
            val maxFps = runCatching {
                when {
                    vCaps.isSizeSupported(1920, 1080) -> vCaps.getSupportedFrameRatesFor(1920, 1080).upper.roundToInt()
                    vCaps.isSizeSupported(1280, 720) -> vCaps.getSupportedFrameRatesFor(1280, 720).upper.roundToInt()
                    else -> 30
                }
            }.getOrDefault(30).coerceIn(15, 120)
            val supports4K = runCatching { vCaps.isSizeSupported(3840, 2160) || vCaps.isSizeSupported(2160, 3840) }.getOrDefault(false)
            val cand = HardwareCodecCapability(
                codecName = info.name,
                mimeType = mime,
                maxWidth = maxW,
                maxHeight = maxH,
                maxFps = maxFps,
                isHardwareAccelerated = isHw,
                supports4K = supports4K
            )
            if (best == null || (cand.isHardwareAccelerated && !best.isHardwareAccelerated) ||
                (cand.isHardwareAccelerated == best.isHardwareAccelerated && cand.maxWidth * cand.maxHeight > best.maxWidth * best.maxHeight)
            ) {
                best = cand
            }
        }
        best
    }.getOrNull()
}
