package app.stillclock

import android.text.format.DateFormat
import java.text.DecimalFormatSymbols
import java.text.SimpleDateFormat
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.DecimalStyle
import java.time.format.FormatStyle
import java.util.Date
import java.util.Locale

data class ClockReading(
    val digits: String,
    val localizedDigits: String,
    val localizedZero: Char,
    val dateLabel: String,
    val period: String,
    val spokenTime: String,
    val interval: Long,
)

class ClockFormatter(
    private val zone: ZoneId,
    locale: Locale,
    private val twentyFourHour: Boolean,
    private val showSeconds: Boolean,
    dateStyle: DateStyle,
) {
    private val zero = DecimalFormatSymbols.getInstance(locale).zeroDigit
    private val timeSkeleton = when {
        twentyFourHour && showSeconds -> "Hms"
        twentyFourHour -> "Hm"
        showSeconds -> "hms"
        else -> "hm"
    }
    private val spoken = SimpleDateFormat(DateFormat.getBestDateTimePattern(locale, timeSkeleton), locale)
        .apply { timeZone = java.util.TimeZone.getTimeZone(zone) }
    private val period = SimpleDateFormat("a", locale)
        .apply { timeZone = java.util.TimeZone.getTimeZone(zone) }

    private val dateFormatter = when (dateStyle) {
        DateStyle.Off -> null
        DateStyle.System -> DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM).withLocale(locale)
        else -> DateTimeFormatter.ofPattern(checkNotNull(dateStyle.pattern), locale)
    }?.withDecimalStyle(DecimalStyle.of(locale))
    private var cachedDay: LocalDate? = null
    private var cachedDateLabel = ""

    fun readingAt(now: Long): ClockReading {
        val value = Instant.ofEpochMilli(now).atZone(zone)
        val hour = if (twentyFourHour) value.hour else (value.hour + 11) % 12 + 1
        val digits = buildString {
            append(if (twentyFourHour) hour.toString().padStart(2, '0') else hour.toString())
            append(':')
            append(value.minute.toString().padStart(2, '0'))
            if (showSeconds) {
                append(':')
                append(value.second.toString().padStart(2, '0'))
            }
        }
        val localized = digits.map { if (it in '0'..'9') zero + (it - '0') else it }.joinToString("")
        val date = Date(now)
        if (dateFormatter != null) {
            val day = value.toLocalDate()
            if (day != cachedDay) {
                cachedDateLabel = dateFormatter.format(day)
                cachedDay = day
            }
        }
        return ClockReading(
            digits = digits,
            localizedDigits = localized,
            localizedZero = zero,
            dateLabel = cachedDateLabel,
            period = if (twentyFourHour) "" else period.format(date),
            spokenTime = spoken.format(date),
            interval = Math.floorDiv(now, if (showSeconds) 1_000L else 60_000L),
        )
    }

    fun delayToNextTick(now: Long): Long {
        val periodMillis = if (showSeconds) 1_000L else 60_000L
        return periodMillis - Math.floorMod(now, periodMillis)
    }
}

