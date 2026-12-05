package com.joeysretro.joey64.launcher.ingame

import android.content.Context
import android.text.format.DateFormat
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.core.os.ConfigurationCompat
import com.joeysretro.joey64.R
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import java.util.TimeZone

/**
 * When a state slot was saved, as the approved slot picker writes it: "Today 9:12 pm", "Yesterday",
 * "Oct 30", and the year added once it isn't this year's ("Oct 30, 2025").
 */
object SlotDates {
    fun label(savedAt: Long, now: Long, zone: TimeZone = TimeZone.getDefault(), locale: Locale = Locale.US): String {
        fun cal(t: Long) = Calendar.getInstance(zone, locale).apply { timeInMillis = t }
        val then = cal(savedAt)
        val today = cal(now)
        fun sameDay(a: Calendar, b: Calendar) = a.get(Calendar.YEAR) == b.get(Calendar.YEAR) && a.get(Calendar.DAY_OF_YEAR) == b.get(Calendar.DAY_OF_YEAR)
        fun fmt(p: String) = SimpleDateFormat(p, locale).apply { timeZone = zone }.format(then.time)
        val yesterday = cal(now).apply { add(Calendar.DAY_OF_YEAR, -1) }
        return when {
            sameDay(then, today) -> "Today " + fmt("h:mm a").lowercase(locale)
            sameDay(then, yesterday) -> "Yesterday"
            then.get(Calendar.YEAR) == today.get(Calendar.YEAR) -> fmt("MMM d")
            else -> fmt("MMM d, yyyy")
        }
    }

    fun localized(context: Context, savedAt: Long, now: Long, withTime: Boolean = false): String {
        val locale = ConfigurationCompat.getLocales(context.resources.configuration)[0] ?: Locale.US
        val zone = TimeZone.getDefault()
        if (locale.language == "en") {
            return if (withTime) SlotDates.withTime(savedAt, now, zone, locale) else label(savedAt, now, zone, locale)
        }
        fun calendar(at: Long) = Calendar.getInstance(zone, locale).apply { timeInMillis = at }
        fun format(skeleton: String) = SimpleDateFormat(DateFormat.getBestDateTimePattern(locale, skeleton), locale)
            .apply { timeZone = zone }.format(java.util.Date(savedAt))
        fun dayOf(cal: Calendar) = cal.get(Calendar.YEAR) to cal.get(Calendar.DAY_OF_YEAR)
        val saved = calendar(savedAt)
        val today = calendar(now)
        val yesterday = calendar(now).apply { add(Calendar.DAY_OF_YEAR, -1) }
        val time = format("jm")
        return when (dayOf(saved)) {
            dayOf(today) -> context.getString(if (withTime) R.string.slot_copy_today_time else R.string.slot_copy_today, time)
            dayOf(yesterday) -> if (withTime) context.getString(R.string.slot_copy_yesterday_time, time)
                else context.getString(R.string.slot_copy_yesterday)
            else -> {
                val date = format(if (saved.get(Calendar.YEAR) == today.get(Calendar.YEAR)) "MMMd" else "yMMMd")
                if (withTime) context.getString(R.string.slot_copy_date_time, date, time) else date
            }
        }
    }

    /**
     * The same with the time always there, as the Saves page writes it (approved mockup 2026-11-08):
     * "Today, 9:12 pm", "Yesterday, 8:40 pm", "Nov 2, 7:05 pm". Two backups of one day stay told apart.
     */
    fun withTime(savedAt: Long, now: Long, zone: TimeZone = TimeZone.getDefault(), locale: Locale = Locale.US): String {
        val time = SimpleDateFormat("h:mm a", locale).apply { timeZone = zone }.format(java.util.Date(savedAt)).lowercase(locale)
        val day = label(savedAt, now, zone, locale)
        return if (day.startsWith("Today ")) "Today, $time" else "$day, $time"
    }
}

@Composable
internal fun displaySlotDate(savedAt: Long, now: Long, withTime: Boolean = false): String {
    // Observe resource configuration changes when the app language changes.
    LocalConfiguration.current
    return SlotDates.localized(LocalContext.current, savedAt, now, withTime)
}
