package com.premiumnotes.app.ui.components

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar

class ReminderTimeTest {

    @Test
    fun todayOrTomorrowIsAlwaysInTheFuture() {
        assertTrue(atTodayOrTomorrow(hour = 20, minute = 0) > System.currentTimeMillis())
    }

    @Test
    fun nextMondayIsAMondayAtRequestedTime() {
        val cal = Calendar.getInstance().apply { timeInMillis = nextMondayAt(hour = 9, minute = 30) }
        assertEquals(Calendar.MONDAY, cal.get(Calendar.DAY_OF_WEEK))
        assertEquals(9, cal.get(Calendar.HOUR_OF_DAY))
        assertEquals(30, cal.get(Calendar.MINUTE))
        assertTrue(cal.timeInMillis > System.currentTimeMillis())
    }

    @Test
    fun daysFromNowAddsRequestedDays() {
        val target = Calendar.getInstance().apply { timeInMillis = atDaysFromNow(days = 2, hour = 9, minute = 0) }
        val expected = Calendar.getInstance().apply { add(Calendar.DAY_OF_YEAR, 2) }
        assertEquals(expected.get(Calendar.DAY_OF_YEAR), target.get(Calendar.DAY_OF_YEAR))
    }
}
