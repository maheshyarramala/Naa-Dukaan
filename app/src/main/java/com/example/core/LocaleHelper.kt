package com.example.core

import android.content.Context
import android.content.ContextWrapper
import android.content.res.AssetManager
import android.content.res.Configuration
import android.content.res.Resources
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

object LocaleHelper {
    const val LANG_TELUGU = "te"
    const val LANG_ENGLISH = "en"

    fun localeFor(languageCode: String): Locale {
        return when (languageCode) {
            LANG_ENGLISH -> Locale.forLanguageTag("en-IN")
            else -> Locale.forLanguageTag("te-IN")
        }
    }

    fun localizedConfiguration(baseContext: Context, languageCode: String): Configuration {
        val locale = localeFor(languageCode)
        Locale.setDefault(locale)
        val config = Configuration(baseContext.resources.configuration)
        config.setLocale(locale)
        return config
    }

    fun localizedContext(baseContext: Context, languageCode: String): Context {
        val config = localizedConfiguration(baseContext, languageCode)
        val configContext = baseContext.createConfigurationContext(config)
        return object : ContextWrapper(baseContext) {
            override fun getResources(): Resources = configContext.resources
            override fun getAssets(): AssetManager = configContext.assets
        }
    }

    fun formatFullDate(timestamp: Long, languageCode: String): String {
        val locale = localeFor(languageCode)
        val pattern = if (languageCode == LANG_TELUGU) "dd MMM yyyy, EEEE" else "EEE, dd MMM yyyy"
        return SimpleDateFormat(pattern, locale).format(Date(timestamp))
    }

    fun formatShortDate(timestamp: Long, languageCode: String): String {
        val locale = localeFor(languageCode)
        return SimpleDateFormat("dd MMM yyyy", locale).format(Date(timestamp))
    }

    fun formatDateTime(timestamp: Long, languageCode: String): String {
        val locale = localeFor(languageCode)
        return SimpleDateFormat("dd MMM yyyy, hh:mm a", locale).format(Date(timestamp))
    }

    fun startOfTodayMillis(now: Long = System.currentTimeMillis()): Long {
        val cal = Calendar.getInstance().apply {
            timeInMillis = now
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        return cal.timeInMillis
    }

    fun daysAgoStartMillis(days: Int, now: Long = System.currentTimeMillis()): Long {
        val cal = Calendar.getInstance().apply {
            timeInMillis = startOfTodayMillis(now)
            add(Calendar.DAY_OF_YEAR, -days)
        }
        return cal.timeInMillis
    }

    fun startOfMonthMillis(now: Long = System.currentTimeMillis()): Long {
        val cal = Calendar.getInstance().apply {
            timeInMillis = startOfTodayMillis(now)
            set(Calendar.DAY_OF_MONTH, 1)
        }
        return cal.timeInMillis
    }

    fun endOfDayMillis(dayTimestamp: Long): Long {
        val cal = Calendar.getInstance().apply {
            timeInMillis = dayTimestamp
            set(Calendar.HOUR_OF_DAY, 23)
            set(Calendar.MINUTE, 59)
            set(Calendar.SECOND, 59)
            set(Calendar.MILLISECOND, 999)
        }
        return cal.timeInMillis
    }

    fun startOfWeekMillis(now: Long = System.currentTimeMillis()): Long {
        val cal = Calendar.getInstance().apply {
            timeInMillis = startOfTodayMillis(now)
            firstDayOfWeek = Calendar.MONDAY
            set(Calendar.DAY_OF_WEEK, Calendar.MONDAY)
            if (timeInMillis > now) {
                add(Calendar.DAY_OF_YEAR, -7)
            }
        }
        return cal.timeInMillis
    }

    fun previousMonthRangeMillis(now: Long = System.currentTimeMillis()): Pair<Long, Long> {
        val startCal = Calendar.getInstance().apply {
            timeInMillis = startOfMonthMillis(now)
            add(Calendar.MONTH, -1)
        }
        val endCal = Calendar.getInstance().apply {
            timeInMillis = startOfMonthMillis(now)
            add(Calendar.MILLISECOND, -1)
        }
        return startCal.timeInMillis to endCal.timeInMillis
    }

    fun yesterdayRangeMillis(now: Long = System.currentTimeMillis()): Pair<Long, Long> {
        val start = daysAgoStartMillis(1, now)
        val end = endOfDayMillis(start)
        return start to end
    }

    fun lastWeekRangeMillis(now: Long = System.currentTimeMillis()): Pair<Long, Long> {
        val thisWeekStart = startOfWeekMillis(now)
        val startCal = Calendar.getInstance().apply {
            timeInMillis = thisWeekStart
            add(Calendar.DAY_OF_YEAR, -7)
        }
        val endMillis = thisWeekStart - 1L
        return startCal.timeInMillis to endMillis
    }

    fun last30DaysRangeMillis(now: Long = System.currentTimeMillis()): Pair<Long, Long> {
        return daysAgoStartMillis(29, now) to endOfDayMillis(now)
    }

    fun last90DaysRangeMillis(now: Long = System.currentTimeMillis()): Pair<Long, Long> {
        return daysAgoStartMillis(89, now) to endOfDayMillis(now)
    }

    fun formatMonthYear(timestamp: Long, languageCode: String): String {
        val locale = localeFor(languageCode)
        return SimpleDateFormat("MMM yyyy", locale).format(Date(timestamp))
    }
}
