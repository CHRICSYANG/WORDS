package com.vocabtrainer.app.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class DateUtilsTest {

    @Test
    fun todayReturnsValidDateWithoutRecursion() {
        val today = DateUtils.today()
        val year = today / 10000
        val month = today / 100 % 100
        val day = today % 100
        assertTrue(year in 2024..2100)
        assertTrue(month in 1..12)
        assertTrue(day in 1..31)
    }

    @Test
    fun plusDaysHandlesMonthAndYearBoundaries() {
        assertEquals(20261231, DateUtils.plusDays(20261230, 1))
        assertEquals(20270101, DateUtils.plusDays(20261231, 1))
        assertEquals(20270228, DateUtils.plusDays(20270131, 28))
        assertEquals(20240229, DateUtils.plusDays(20240228, 1))
        assertEquals(20261201, DateUtils.plusDays(20261203, -2))
    }
}
