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

    @Test
    fun firstDueDateStartsOneMonthAfterMoveIn() {
        // Anniversary cycle on Dec 29 -> first due Jan 29 (never immediately due on Dec 29)
        assertEquals(
            "2027-01" to "2027-01-29",
            Formatters.computeFirstDueDate("2026-12-29", BillingCycle.ANNIVERSARY, 5),
        )
        // Jan 31 anniversary -> Feb 28 (2026) and Feb 29 (2024)
        assertEquals(
            "2026-02" to "2026-02-28",
            Formatters.computeFirstDueDate("2026-01-31", BillingCycle.ANNIVERSARY, 5),
        )
        assertEquals(
            "2024-02" to "2024-02-29",
            Formatters.computeFirstDueDate("2024-01-31", BillingCycle.ANNIVERSARY, 5),
        )
        // Fixed day 5 after Dec 29 -> Jan 5 is only 7 days away (<20), so advances to Feb 5
        assertEquals(
            "2027-02" to "2027-02-05",
            Formatters.computeFirstDueDate("2026-12-29", BillingCycle.FIXED_DATE, 5),
        )
        // Fixed day 25 after Dec 1 -> Jan 25 is 55 days away; Fixed day 5 after Dec 1 -> Jan 5 (35 days away)
        assertEquals(
            "2027-01" to "2027-01-05",
            Formatters.computeFirstDueDate("2026-12-01", BillingCycle.FIXED_DATE, 5),
        )
    }

    @Test
    fun formatIdNumberSupportsFullAndLegacyAadhaar() {
        assertEquals("1234 5678 9012", Formatters.formatIdNumber("Aadhaar", "123456789012"))
        assertEquals("XXXX-XXXX-4821", Formatters.formatIdNumber("Aadhaar", "4821"))
        assertEquals("ABCDE1234F", Formatters.formatIdNumber("PAN", "ABCDE1234F"))
        assertEquals("", Formatters.formatIdNumber("Aadhaar", ""))
    }
}
