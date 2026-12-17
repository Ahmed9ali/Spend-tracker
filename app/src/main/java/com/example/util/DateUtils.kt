package com.example.util

import java.text.DecimalFormat
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import java.util.TimeZone

data class AppDate(
    val year: Int,
    val month: Int, // 1..12
    val day: Int,   // 1..31
) : Comparable<AppDate> {

    fun toEpochDay(): Long {
        val cal = Calendar.getInstance(UTC_TZ).apply {
            clear()
            set(year, month - 1, day, 0, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }
        return cal.timeInMillis / MILLIS_PER_DAY
    }

    fun toMillisLocal(): Long {
        val cal = Calendar.getInstance().apply {
            clear()
            set(year, month - 1, day, 12, 0, 0)
        }
        return cal.timeInMillis
    }

    fun minusDays(days: Int): AppDate {
        val cal = Calendar.getInstance(UTC_TZ).apply {
            clear()
            set(year, month - 1, day, 0, 0, 0)
            add(Calendar.DAY_OF_MONTH, -days)
        }
        return AppDate(
            year = cal.get(Calendar.YEAR),
            month = cal.get(Calendar.MONTH) + 1,
            day = cal.get(Calendar.DAY_OF_MONTH),
        )
    }

    fun plusDays(days: Int): AppDate = minusDays(-days)

    fun daysInMonth(): Int {
        val cal = Calendar.getInstance(UTC_TZ).apply {
            clear()
            set(year, month - 1, 1)
        }
        return cal.getActualMaximum(Calendar.DAY_OF_MONTH)
    }

    fun firstDayOfMonth(): AppDate = AppDate(year, month, 1)

    fun lastDayOfMonth(): AppDate = AppDate(year, month, daysInMonth())

    fun previousMonth(): AppDate {
        return if (month == 1) AppDate(year - 1, 12, 1) else AppDate(year, month - 1, 1)
    }

    fun nextMonth(): AppDate {
        return if (month == 12) AppDate(year + 1, 1, 1) else AppDate(year, month + 1, 1)
    }

    fun formatMonthYear(): String {
        val cal = Calendar.getInstance().apply {
            clear()
            set(year, month - 1, 1)
        }
        return SimpleDateFormat("MMMM yyyy", Locale.getDefault()).format(cal.time)
    }

    fun formatShortMonthDay(): String {
        val cal = Calendar.getInstance().apply {
            clear()
            set(year, month - 1, day)
        }
        return SimpleDateFormat("MMM d", Locale.getDefault()).format(cal.time)
    }

    fun formatFullDate(): String {
        val cal = Calendar.getInstance().apply {
            clear()
            set(year, month - 1, day)
        }
        return SimpleDateFormat("EEE, MMM d, yyyy", Locale.getDefault()).format(cal.time)
    }

    fun formatDayOfWeekShort(): String {
        val cal = Calendar.getInstance().apply {
            clear()
            set(year, month - 1, day)
        }
        return SimpleDateFormat("EEE", Locale.getDefault()).format(cal.time)
    }

    fun formatDayOfWeekFull(): String {
        val cal = Calendar.getInstance().apply {
            clear()
            set(year, month - 1, day)
        }
        return SimpleDateFormat("EEEE", Locale.getDefault()).format(cal.time)
    }

    fun formatMonthDayYear(): String {
        val cal = Calendar.getInstance().apply {
            clear()
            set(year, month - 1, day)
        }
        return SimpleDateFormat("MMM d, yyyy", Locale.getDefault()).format(cal.time)
    }

    fun weekStartMonday(): AppDate {
        val cal = Calendar.getInstance(UTC_TZ).apply {
            clear()
            set(year, month - 1, day, 0, 0, 0)
        }
        val dow = cal.get(Calendar.DAY_OF_WEEK)
        val offsetFromMonday = when (dow) {
            Calendar.MONDAY -> 0
            Calendar.TUESDAY -> 1
            Calendar.WEDNESDAY -> 2
            Calendar.THURSDAY -> 3
            Calendar.FRIDAY -> 4
            Calendar.SATURDAY -> 5
            else -> 6 // Sunday
        }
        return minusDays(offsetFromMonday)
    }

    fun weekEndSunday(): AppDate = weekStartMonday().plusDays(6)

    fun relativeLabel(today: AppDate = today()): String {
        val todayEpoch = today.toEpochDay()
        val thisEpoch = toEpochDay()
        return when (thisEpoch - todayEpoch) {
            0L -> "Today • ${formatShortMonthDay()}"
            -1L -> "Yesterday • ${formatShortMonthDay()}"
            else -> formatFullDate()
        }
    }

    override fun compareTo(other: AppDate): Int {
        return compareValuesBy(this, other, AppDate::year, AppDate::month, AppDate::day)
    }

    companion object {
        private const val MILLIS_PER_DAY = 86_400_000L
        private val UTC_TZ: TimeZone = TimeZone.getTimeZone("UTC")

        fun today(): AppDate {
            val cal = Calendar.getInstance()
            return AppDate(
                year = cal.get(Calendar.YEAR),
                month = cal.get(Calendar.MONTH) + 1,
                day = cal.get(Calendar.DAY_OF_MONTH),
            )
        }

        fun fromEpochDay(epochDay: Long): AppDate {
            val cal = Calendar.getInstance(UTC_TZ).apply {
                timeInMillis = epochDay * MILLIS_PER_DAY
            }
            return AppDate(
                year = cal.get(Calendar.YEAR),
                month = cal.get(Calendar.MONTH) + 1,
                day = cal.get(Calendar.DAY_OF_MONTH),
            )
        }

        fun fromUtcMillis(utcMillis: Long): AppDate {
            val cal = Calendar.getInstance(UTC_TZ).apply {
                timeInMillis = utcMillis
            }
            return AppDate(
                year = cal.get(Calendar.YEAR),
                month = cal.get(Calendar.MONTH) + 1,
                day = cal.get(Calendar.DAY_OF_MONTH),
            )
        }
    }
}

object FormatUtils {
    private val wholeMoneyFormat = DecimalFormat("#,##0")
    private val decimalMoneyFormat = DecimalFormat("#,##0.00")
    private val qtyFormat = DecimalFormat("#,##0.##")

    fun formatCurrency(amount: Double, symbol: String): String {
        val isWhole = kotlin.math.abs(amount - amount.toLong()) < 0.005
        val formatted = if (isWhole) wholeMoneyFormat.format(amount) else decimalMoneyFormat.format(amount)
        return "$symbol$formatted"
    }

    fun formatQuantityUnit(quantity: Double?, unit: String?): String? {
        if (quantity == null && unit.isNullOrBlank()) return null
        val qtyStr = quantity?.let { qtyFormat.format(it) }.orEmpty()
        val unitStr = unit?.trim().orEmpty()
        return listOf(qtyStr, unitStr).filter { it.isNotBlank() }.joinToString(" ").ifBlank { null }
    }

    fun formatQuantityOnly(quantity: Double?): String? = quantity?.let { qtyFormat.format(it) }
}
