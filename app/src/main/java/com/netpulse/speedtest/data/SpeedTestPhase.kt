package com.netpulse.speedtest.data

enum class SpeedTestPhase(val displayLabel: String) {
    IDLE("READY"),
    PING("MEASURING PING"),
    DOWNLOAD("TESTING DOWNLOAD"),
    UPLOAD("TESTING UPLOAD"),
    COMPLETED("TEST COMPLETE"),
    ERROR("TEST FAILED")
}

enum class TestStatus(val label: String) {
    COMPLETED("Completed"),
    PARTIAL("Partial"),
    FAILED("Failed");

    companion object {
        fun fromStorage(value: String): TestStatus {
            return entries.firstOrNull { it.name == value } ?: COMPLETED
        }
    }
}
