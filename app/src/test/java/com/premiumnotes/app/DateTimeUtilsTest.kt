package com.premiumnotes.app

import com.premiumnotes.app.utilities.DateTimeUtils
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DateTimeUtilsTest {
    @Test
    fun isOverdue_returnsTrueForPastIncompleteReminder() {
        val now = 1_000_000L
        assertTrue(DateTimeUtils.isOverdue(triggerAtMillis = now - 5_000L, isCompleted = false, nowMillis = now))
        assertFalse(DateTimeUtils.isOverdue(triggerAtMillis = now - 5_000L, isCompleted = true, nowMillis = now))
        assertFalse(DateTimeUtils.isOverdue(triggerAtMillis = now + 5_000L, isCompleted = false, nowMillis = now))
    }
}
