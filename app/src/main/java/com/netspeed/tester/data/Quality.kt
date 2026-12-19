package com.netspeed.tester.data

import kotlin.math.ln
import kotlin.math.roundToInt

enum class Rating { GREAT, OK, POOR }

data class UseCase(val name: String, val rating: Rating)

data class Quality(val score: Int, val label: String, val useCases: List<UseCase>)

/** Derives an overall score and per-activity suitability from measured values. */
object QualityAnalyzer {

    private fun scoreLog(v: Double, cap: Double): Double = (ln(1 + v) / ln(1 + cap)).coerceIn(0.0, 1.0)

    fun analyze(downBps: Double?, upBps: Double?, pingMs: Double?, jitterMs: Double?): Quality? {
        val down = downBps?.let { it * 8 / 1_000_000.0 } // Mbps (decimal)
        val up = upBps?.let { it * 8 / 1_000_000.0 }

        var total = 0.0
        var weight = 0.0
        if (down != null) { total += 0.40 * scoreLog(down, 200.0); weight += 0.40 }
        if (up != null) { total += 0.20 * scoreLog(up, 100.0); weight += 0.20 }
        if (pingMs != null) { total += 0.25 * (1 - pingMs / 200.0).coerceIn(0.0, 1.0); weight += 0.25 }
        if (jitterMs != null) { total += 0.15 * (1 - jitterMs / 50.0).coerceIn(0.0, 1.0); weight += 0.15 }
        if (weight == 0.0) return null

        val score = (total / weight * 100).roundToInt().coerceIn(0, 100)
        val label = when {
            score >= 85 -> "Excellent"
            score >= 65 -> "Good"
            score >= 40 -> "Fair"
            else -> "Poor"
        }

        val cases = ArrayList<UseCase>()
        if (down != null) {
            cases.add(
                UseCase(
                    "Web & social",
                    when {
                        down >= 10 && (pingMs == null || pingMs < 150) -> Rating.GREAT
                        down >= 3 -> Rating.OK
                        else -> Rating.POOR
                    }
                )
            )
            cases.add(
                UseCase(
                    "HD / 4K streaming",
                    when {
                        down >= 25 -> Rating.GREAT
                        down >= 5 -> Rating.OK
                        else -> Rating.POOR
                    }
                )
            )
        }
        if (pingMs != null && jitterMs != null) {
            cases.add(
                UseCase(
                    "Online gaming",
                    when {
                        pingMs < 50 && jitterMs < 15 -> Rating.GREAT
                        pingMs < 100 && jitterMs < 30 -> Rating.OK
                        else -> Rating.POOR
                    }
                )
            )
        }
        if (down != null && up != null && pingMs != null) {
            cases.add(
                UseCase(
                    "Video calls",
                    when {
                        down >= 5 && up >= 3 && pingMs < 100 -> Rating.GREAT
                        down >= 2 && up >= 1 && pingMs < 200 -> Rating.OK
                        else -> Rating.POOR
                    }
                )
            )
        }
        if (up != null) {
            cases.add(
                UseCase(
                    "Cloud backup & uploads",
                    when {
                        up >= 20 -> Rating.GREAT
                        up >= 5 -> Rating.OK
                        else -> Rating.POOR
                    }
                )
            )
        }
        return Quality(score, label, cases)
    }
}
