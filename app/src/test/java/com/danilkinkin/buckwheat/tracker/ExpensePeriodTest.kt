package com.danilkinkin.buckwheat.tracker

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class ExpensePeriodTest {
    @Test
    fun weekStartsOnMondayAcrossYearBoundary() {
        val sunday = LocalDate.of(2027, 1, 3)
        assertEquals(LocalDate.of(2026, 12, 28), ExpensePeriod.WEEK.start(sunday))
        assertTrue(ExpensePeriod.WEEK.contains(sunday, sunday))
        assertFalse(ExpensePeriod.WEEK.contains(sunday.plusDays(1), sunday))
    }

    @Test
    fun monthAndYearUseExclusiveEnd() {
        val leapDay = LocalDate.of(2028, 2, 29)
        assertEquals(LocalDate.of(2028, 2, 1), ExpensePeriod.MONTH.start(leapDay))
        assertTrue(ExpensePeriod.MONTH.contains(leapDay, leapDay))
        assertFalse(ExpensePeriod.MONTH.contains(leapDay.plusDays(1), leapDay))
        assertEquals(LocalDate.of(2029, 1, 1), ExpensePeriod.YEAR.shift(ExpensePeriod.YEAR.start(leapDay), 1))
    }
}
