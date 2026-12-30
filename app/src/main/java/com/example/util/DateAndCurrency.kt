package com.example.util

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import com.example.data.AdminConfig
import com.example.data.BillingCycle
import com.example.data.RentObligation
import com.example.data.RentStatus
import java.net.URLEncoder
import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.util.Calendar
import java.util.Locale
import java.util.TimeZone
import kotlin.math.abs
import kotlin.math.min

object Formatters {
    private val istZone: TimeZone = TimeZone.getTimeZone(AdminConfig.TIMEZONE_ID)
    private val indiaLocale: Locale = Locale("en", "IN")

    private fun groupIndianDigits(digits: String): String {
        if (digits.length <= 3) return digits
        val lastThree = digits.takeLast(3)
        val remaining = digits.dropLast(3)
        val groupedRest = remaining.reversed().chunked(2).joinToString(",").reversed()
        return "$groupedRest,$lastThree"
    }

    fun formatInr(amount: Double, showSign: Boolean = false): String {
        val prefix = when {
            showSign && amount > 0 -> "+"
            amount < 0 -> "-"
            else -> ""
        }
        val absVal = abs(amount)
        val roundedTwo = kotlin.math.round(absVal * 100.0) / 100.0
        val whole = roundedTwo.toLong()
        val frac = kotlin.math.round((roundedTwo - whole) * 100.0).toInt()
        val wholeGrouped = groupIndianDigits(whole.toString())
        val formatted = if (frac == 0) {
            wholeGrouped
        } else {
            val fracStr = String.format(Locale.US, "%02d", frac).trimEnd('0')
            "$wholeGrouped.$fracStr"
        }
        return "$prefix₹$formatted"
    }

    fun formatCompactInr(amount: Double): String {
        val absVal = abs(amount)
        val sign = if (amount < 0) "-" else ""
        return when {
            absVal >= 1_00_00_000 -> "${sign}₹${String.format(indiaLocale, "%.1fCr", absVal / 1_00_00_000)}"
            absVal >= 1_00_000 -> "${sign}₹${String.format(indiaLocale, "%.1fL", absVal / 1_00_000)}"
            absVal >= 1_000 -> "${sign}₹${String.format(indiaLocale, "%.1fk", absVal / 1_000)}"
            else -> formatInr(amount)
        }
    }

    fun todayIso(): String {
        val cal = Calendar.getInstance(istZone)
        return String.format(
            Locale.US,
            "%04d-%02d-%02d",
            cal.get(Calendar.YEAR),
            cal.get(Calendar.MONTH) + 1,
            cal.get(Calendar.DAY_OF_MONTH),
        )
    }

    fun currentMonthKey(): String = todayIso().substring(0, 7)

    fun shiftMonth(monthKey: String, deltaMonths: Int): String {
        val parts = monthKey.split("-")
        val year = parts.getOrNull(0)?.toIntOrNull() ?: return currentMonthKey()
        val month = (parts.getOrNull(1)?.toIntOrNull() ?: 1) - 1
        val cal = Calendar.getInstance(istZone).apply {
            clear()
            set(year, month, 1)
            add(Calendar.MONTH, deltaMonths)
        }
        return String.format(Locale.US, "%04d-%02d", cal.get(Calendar.YEAR), cal.get(Calendar.MONTH) + 1)
    }

    fun monthLabel(monthKey: String): String {
        val parts = monthKey.split("-")
        val year = parts.getOrNull(0)?.toIntOrNull() ?: return monthKey
        val month = (parts.getOrNull(1)?.toIntOrNull() ?: 1).coerceIn(1, 12)
        val names = arrayOf(
            "Jan", "Feb", "Mar", "Apr", "May", "Jun",
            "Jul", "Aug", "Sep", "Oct", "Nov", "Dec"
        )
        return "${names[month - 1]} $year"
    }

    fun fullMonthLabel(monthKey: String): String {
        val parts = monthKey.split("-")
        val year = parts.getOrNull(0)?.toIntOrNull() ?: return monthKey
        val month = (parts.getOrNull(1)?.toIntOrNull() ?: 1).coerceIn(1, 12)
        val names = arrayOf(
            "January", "February", "March", "April", "May", "June",
            "July", "August", "September", "October", "November", "December"
        )
        return "${names[month - 1]} $year"
    }

    fun displayDate(isoDate: String): String {
        val parts = isoDate.split("-")
        if (parts.size != 3) return isoDate
        val year = parts[0]
        val month = (parts[1].toIntOrNull() ?: 1).coerceIn(1, 12)
        val day = parts[2].toIntOrNull() ?: 1
        val names = arrayOf(
            "Jan", "Feb", "Mar", "Apr", "May", "Jun",
            "Jul", "Aug", "Sep", "Oct", "Nov", "Dec"
        )
        return "$day ${names[month - 1]} $year"
    }

    fun isLeapYear(year: Int): Boolean =
        (year % 4 == 0 && year % 100 != 0) || (year % 400 == 0)

    fun daysInMonth(year: Int, month1Based: Int): Int = when (month1Based) {
        1, 3, 5, 7, 8, 10, 12 -> 31
        4, 6, 9, 11 -> 30
        2 -> if (isLeapYear(year)) 29 else 28
        else -> 30
    }

    /**
     * Computes due date YYYY-MM-DD safely handling month lengths (28/29/30/31) and leap years.
     */
    fun computeDueDate(
        monthKey: String,
        billingCycle: BillingCycle,
        moveInDate: String,
        fixedDueDay: Int,
    ): String {
        val parts = monthKey.split("-")
        val year = parts.getOrNull(0)?.toIntOrNull() ?: Calendar.getInstance(istZone).get(Calendar.YEAR)
        val month = (parts.getOrNull(1)?.toIntOrNull() ?: 1).coerceIn(1, 12)
        val maxDay = daysInMonth(year, month)
        val desiredDay = when (billingCycle) {
            BillingCycle.ANNIVERSARY -> moveInDate.split("-").getOrNull(2)?.toIntOrNull() ?: fixedDueDay
            BillingCycle.FIXED_DATE -> fixedDueDay
        }.coerceIn(1, 31)
        val clampedDay = min(desiredDay, maxDay)
        return String.format(Locale.US, "%04d-%02d-%02d", year, month, clampedDay)
    }

    /**
     * Computes the first rent due date 1 full month after move-in so a newly added
     * tenant is never marked overdue immediately on their entry date.
     */
    fun computeFirstDueDate(
        moveInDate: String,
        billingCycle: BillingCycle,
        fixedDueDay: Int,
    ): Pair<String, String> {
        val moveInMonth = if (moveInDate.length >= 7) moveInDate.substring(0, 7) else currentMonthKey()
        var firstMonth = shiftMonth(moveInMonth, 1)
        var firstDueDate = computeDueDate(firstMonth, billingCycle, moveInDate, fixedDueDay)
        // If fixed due day in next month is less than 20 days after move-in, advance one more month
        // so the tenant gets ~1 full month before their first due date.
        if (billingCycle == BillingCycle.FIXED_DATE && isValidIsoDate(moveInDate) && daysBetween(moveInDate, firstDueDate) < 20) {
            firstMonth = shiftMonth(firstMonth, 1)
            firstDueDate = computeDueDate(firstMonth, billingCycle, moveInDate, fixedDueDay)
        }
        return firstMonth to firstDueDate
    }

    fun formatIdNumber(idType: String, raw: String?): String {
        val clean = raw?.trim().orEmpty()
        if (clean.isEmpty()) return ""
        val digits = clean.filter { it.isDigit() }
        return if (idType.equals("Aadhaar", ignoreCase = true)) {
            when {
                digits.length == 12 -> "${digits.substring(0, 4)} ${digits.substring(4, 8)} ${digits.substring(8, 12)}"
                digits.length == 4 -> "XXXX-XXXX-$digits"
                else -> clean
            }
        } else clean
    }

    fun isoToEpochMillis(isoDate: String): Long? {
        val parts = isoDate.split("-")
        if (parts.size != 3) return null
        val y = parts[0].toIntOrNull() ?: return null
        val m = (parts[1].toIntOrNull() ?: return null) - 1
        val d = parts[2].toIntOrNull() ?: return null
        val utc = TimeZone.getTimeZone("UTC")
        return Calendar.getInstance(utc).apply {
            clear()
            set(y, m, d, 0, 0, 0)
        }.timeInMillis
    }

    fun epochMillisToIso(millis: Long): String {
        val utc = TimeZone.getTimeZone("UTC")
        val cal = Calendar.getInstance(utc).apply { timeInMillis = millis }
        return String.format(
            Locale.US,
            "%04d-%02d-%02d",
            cal.get(Calendar.YEAR),
            cal.get(Calendar.MONTH) + 1,
            cal.get(Calendar.DAY_OF_MONTH),
        )
    }

    fun daysBetween(startIso: String, endIso: String): Int {
        val s = parseCalendar(startIso) ?: return 0
        val e = parseCalendar(endIso) ?: return 0
        val diffMs = e.timeInMillis - s.timeInMillis
        return (diffMs / (1000L * 60L * 60L * 24L)).toInt()
    }

    fun overdueDays(dueDateIso: String, todayIso: String = todayIso()): Int =
        daysBetween(dueDateIso, todayIso).coerceAtLeast(0)

    fun effectiveStatus(amountDue: Double, amountPaid: Double, dueDateIso: String, todayIso: String = todayIso()): RentStatus {
        return when {
            amountPaid + 0.01 >= amountDue -> RentStatus.PAID
            todayIso > dueDateIso -> RentStatus.OVERDUE
            amountPaid > 0.01 -> RentStatus.PARTIALLY_PAID
            else -> RentStatus.PENDING
        }
    }

    fun isValidIsoDate(value: String): Boolean {
        if (!Regex("^\\d{4}-\\d{2}-\\d{2}$").matches(value)) return false
        val parts = value.split("-")
        val y = parts[0].toIntOrNull() ?: return false
        val m = parts[1].toIntOrNull() ?: return false
        val d = parts[2].toIntOrNull() ?: return false
        if (m !in 1..12) return false
        return d in 1..daysInMonth(y, m)
    }

    fun monthsBetweenInclusive(startMonthKey: String, endMonthKey: String): List<String> {
        if (startMonthKey > endMonthKey) return emptyList()
        val result = mutableListOf<String>()
        var cursor = startMonthKey
        var safety = 0
        while (cursor <= endMonthKey && safety < 48) {
            result.add(cursor)
            cursor = shiftMonth(cursor, 1)
            safety++
        }
        return result
    }

    fun sanitizePhoneForIndia(raw: String): String {
        val digits = raw.filter { it.isDigit() }
        return when {
            digits.length == 10 -> "91$digits"
            digits.startsWith("0") && digits.length == 11 -> "91${digits.drop(1)}"
            else -> digits
        }
    }

    private fun parseCalendar(iso: String): Calendar? {
        val parts = iso.split("-")
        if (parts.size != 3) return null
        val y = parts[0].toIntOrNull() ?: return null
        val m = (parts[1].toIntOrNull() ?: return null) - 1
        val d = parts[2].toIntOrNull() ?: return null
        return Calendar.getInstance(istZone).apply {
            clear()
            set(y, m, d, 0, 0, 0)
        }
    }

    fun buildRentReminderMessage(
        tenantName: String,
        overdueObligations: List<RentObligation>,
    ): String {
        if (overdueObligations.isEmpty()) {
            return "Dear $tenantName, this is a polite reminder regarding your rent for RAM BHAVAN (রাম ভবন). Thank you."
        }
        if (overdueObligations.size == 1) {
            val item = overdueObligations.first()
            val remaining = formatInr(item.remainingAmount)
            val month = fullMonthLabel(item.billingMonth)
            return "Dear $tenantName, your rent of $remaining for $month is outstanding. Please pay your rent as soon as possible. Thank you."
        }
        val total = formatInr(overdueObligations.sumOf { it.remainingAmount })
        val monthsList = overdueObligations.sortedBy { it.billingMonth }
            .joinToString(", ") { "${monthLabel(it.billingMonth)} (${formatInr(it.remainingAmount)})" }
        return "Dear $tenantName, your rent is outstanding for ${overdueObligations.size} months: $monthsList. Total outstanding balance: $total. Please pay your rent as soon as possible. Thank you."
    }
}

object ContactIntents {
    fun dialTenant(context: Context, phoneNumber: String) {
        val cleaned = phoneNumber.trim()
        if (cleaned.isEmpty()) {
            Toast.makeText(context, "Phone number is missing", Toast.LENGTH_SHORT).show()
            return
        }
        val intent = Intent(Intent.ACTION_DIAL, Uri.parse("tel:$cleaned"))
        try {
            context.startActivity(intent)
        } catch (_: ActivityNotFoundException) {
            Toast.makeText(context, "No phone dialer found on this device", Toast.LENGTH_SHORT).show()
        }
    }

    fun sendSmsReminder(context: Context, phoneNumber: String, message: String) {
        val cleaned = phoneNumber.trim()
        if (cleaned.isEmpty()) {
            Toast.makeText(context, "Phone number is missing", Toast.LENGTH_SHORT).show()
            return
        }
        val intent = Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:$cleaned")).apply {
            putExtra("sms_body", message)
        }
        try {
            context.startActivity(intent)
        } catch (_: ActivityNotFoundException) {
            Toast.makeText(context, "No messaging app found on this device", Toast.LENGTH_SHORT).show()
        }
    }

    fun sendWhatsAppReminder(context: Context, phoneNumber: String, message: String) {
        val waNumber = Formatters.sanitizePhoneForIndia(phoneNumber)
        if (waNumber.length < 10) {
            Toast.makeText(context, "Invalid phone number for WhatsApp", Toast.LENGTH_SHORT).show()
            return
        }
        val encoded = URLEncoder.encode(message, "UTF-8")
        val uri = Uri.parse("https://wa.me/$waNumber?text=$encoded")
        val intent = Intent(Intent.ACTION_VIEW, uri)
        try {
            context.startActivity(intent)
        } catch (_: ActivityNotFoundException) {
            Toast.makeText(context, "WhatsApp is not installed on this device", Toast.LENGTH_SHORT).show()
        }
    }
}
