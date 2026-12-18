package com.speedpulse.app

import java.util.Locale

enum class Level { GOOD, FAIR, POOR }

data class UseCaseVerdict(val label: String, val level: Level, val reason: String)

/** Grade is "A".."F", or "--" when loaded latency was not measured. */
data class BloatGrade(val grade: String, val addedMs: Double)

data class HistorySummary(
    val count: Int,
    val avgDownload: Double,
    val bestDownload: Double,
    val avgUpload: Double,
    val bestPing: Double
)

object Insights {

    /** Latency added by network load. Lower added latency = less bufferbloat. */
    fun bloatGrade(idlePing: Double, loadedPing: Double): BloatGrade {
        if (idlePing <= 0.0 || loadedPing <= 0.0) return BloatGrade("--", 0.0)
        val added = (loadedPing - idlePing).coerceAtLeast(0.0)
        val grade = when {
            added < 30 -> "A"
            added < 60 -> "B"
            added < 100 -> "C"
            added < 200 -> "D"
            else -> "F"
        }
        return BloatGrade(grade, added)
    }

    fun useCaseVerdicts(
        down: Double,
        up: Double,
        ping: Double,
        jitter: Double,
        bloat: BloatGrade
    ): List<UseCaseVerdict> {
        val streaming = when {
            down >= 25 -> UseCaseVerdict("Streaming", Level.GOOD, "Enough for 4K streaming (25+ Mbps).")
            down >= 5 -> UseCaseVerdict("Streaming", Level.FAIR, "Good for HD. 4K may buffer.")
            else -> UseCaseVerdict("Streaming", Level.POOR, "Below 5 Mbps. Video will buffer often.")
        }

        val calls = when {
            up >= 3 && down >= 3 && ping < 100 && jitter < 30 ->
                UseCaseVerdict("Calls", Level.GOOD, "Stable HD video calls in both directions.")
            up >= 1.5 && down >= 1.5 && ping < 200 ->
                UseCaseVerdict("Calls", Level.FAIR, "Calls work but may stutter when the network is busy.")
            else -> UseCaseVerdict("Calls", Level.POOR, "Calls will likely lag or drop.")
        }

        val gaming = when {
            ping > 0 && ping < 40 && jitter < 10 && (bloat.grade == "A" || bloat.grade == "B") ->
                UseCaseVerdict("Gaming", Level.GOOD, "Low, steady latency. Responsive for online games.")
            ping > 0 && ping < 80 && jitter < 25 ->
                UseCaseVerdict("Gaming", Level.FAIR, "Playable, but expect occasional lag spikes.")
            else -> UseCaseVerdict("Gaming", Level.POOR, "High or unstable latency. Expect lag.")
        }

        val browsing = when {
            down >= 10 && ping < 100 -> UseCaseVerdict("Browsing", Level.GOOD, "Fast pages and downloads.")
            down >= 3 -> UseCaseVerdict("Browsing", Level.FAIR, "Pages load fine, large downloads are slow.")
            else -> UseCaseVerdict("Browsing", Level.POOR, "Pages will load slowly.")
        }

        return listOf(streaming, calls, gaming, browsing)
    }

    fun summarize(records: List<SpeedTestRecord>): HistorySummary? {
        if (records.isEmpty()) return null
        val pings = records.map { it.pingMs }.filter { it > 0 }
        return HistorySummary(
            count = records.size,
            avgDownload = records.map { it.downloadMbps }.average(),
            bestDownload = records.maxOf { it.downloadMbps },
            avgUpload = records.map { it.uploadMbps }.average(),
            bestPing = pings.minOrNull() ?: 0.0
        )
    }

    fun toCsv(records: List<SpeedTestRecord>): String {
        val sb = StringBuilder()
        sb.append("timestamp,connection,ping_ms,jitter_ms,loaded_ping_ms,download_mbps,upload_mbps\n")
        records.forEach { r ->
            sb.append(quote(r.timestamp)).append(',')
            sb.append(quote(r.connectionType)).append(',')
            sb.append(String.format(Locale.US, "%.2f,%.2f,%.2f,%.2f,%.2f",
                r.pingMs, r.jitterMs, r.loadedPingMs, r.downloadMbps, r.uploadMbps))
            sb.append('\n')
        }
        return sb.toString()
    }

    private fun quote(value: String): String = "\"" + value.replace("\"", "\"\"") + "\""
}
