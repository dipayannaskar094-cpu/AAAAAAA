package com.example

import com.example.data.BillingCycle
import com.example.data.RentStatus
import com.example.util.Formatters
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class RentMathUnitTest {
    @Test
    fun leapYearAndMonthLengthsHandledCorrectly() {
        assertTrue(Formatters.isLeapYear(2024))
        assertFalse(Formatters.isLeapYear(2026))
        assertEquals(29, Formatters.daysInMonth(2024, 2))
        assertEquals(28, Formatters.daysInMonth(2026, 2))
        assertEquals(30, Formatters.daysInMonth(2026, 4))
        assertEquals(31, Formatters.daysInMonth(2026, 12))
    }

    @Test
    fun anniversaryDueDateClampsToLastDayOfShortMonth() {
        // Moved in on Jan 31 -> Feb 2026 due date must be Feb 28; Feb 2024 must be Feb 29
        assertEquals(
            "2026-02-28",
            Formatters.computeDueDate("2026-02", BillingCycle.ANNIVERSARY, "2026-01-31", 5),
        )
        assertEquals(
            "2024-02-29",
            Formatters.computeDueDate("2024-02", BillingCycle.ANNIVERSARY, "2024-01-31", 5),
        )
        assertEquals(
            "2026-04-30",
            Formatters.computeDueDate("2026-04", BillingCycle.FIXED_DATE, "2026-01-01", 31),
        )
    }

    @Test
    fun partialPaymentNeverMarkedAsPaid() {
        assertEquals(RentStatus.PARTIALLY_PAID, Formatters.effectiveStatus(8000.0, 4000.0, "2026-12-30", "2026-12-10"))
        assertEquals(RentStatus.OVERDUE, Formatters.effectiveStatus(8000.0, 4000.0, "2026-12-05", "2026-12-10"))
        assertEquals(RentStatus.PENDING, Formatters.effectiveStatus(8000.0, 0.0, "2026-12-30", "2026-12-10"))
        assertEquals(RentStatus.PAID, Formatters.effectiveStatus(8000.0, 8000.0, "2026-12-05", "2026-12-10"))
    }

    @Test
    fun indianRupeeFormattingAndOverdueDays() {
        assertEquals("₹1,25,000", Formatters.formatInr(125000.0))
        assertEquals("-₹4,500", Formatters.formatInr(-4500.0))
        assertEquals(5, Formatters.overdueDays("2026-12-05", "2026-12-10"))
        assertEquals(0, Formatters.overdueDays("2026-12-20", "2026-12-10"))
    }
}
