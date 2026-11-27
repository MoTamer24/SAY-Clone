package com.example.ui

import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

object FormatUtils {
    private val egpFormatter = NumberFormat.getNumberInstance(Locale.US).apply {
        minimumFractionDigits = 2
        maximumFractionDigits = 2
    }

    private val shortDateFormatter = SimpleDateFormat("dd MMM, hh:mm a", Locale.US)
    private val relativeDayFormatter = SimpleDateFormat("dd MMM yyyy", Locale.US)

    fun formatEgp(amount: Double, includeSign: String = ""): String {
        return "$includeSign${egpFormatter.format(amount)} EGP"
    }

    fun formatCompactNumber(amount: Double): String {
        return egpFormatter.format(amount)
    }

    fun formatTimestamp(timestamp: Long): String {
        return shortDateFormatter.format(Date(timestamp))
    }

    fun formatDateOnly(timestamp: Long): String {
        return relativeDayFormatter.format(Date(timestamp))
    }

    fun startOfCurrentMonthMillis(nowMillis: Long = System.currentTimeMillis()): Long {
        val cal = Calendar.getInstance().apply {
            timeInMillis = nowMillis
            set(Calendar.DAY_OF_MONTH, 1)
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        return cal.timeInMillis
    }
}
