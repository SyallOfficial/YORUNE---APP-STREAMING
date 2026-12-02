package com.example.data.domain

import com.example.data.local.UserPreferencesRepository.StoredStreakSnapshot
import com.example.data.model.GreetingInfo
import com.example.data.model.StreakDayStatus
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone

data class StreakCalculationResult(
    val currentStreak: Int,
    val longestStreak: Int,
    val lastLoginDate: String,
    val activityDates: Set<String>,
    val loggedInToday: Boolean,
    val streakWasReset: Boolean
)

data class EvaluatedDisplayStreak(
    val effectiveCurrentStreak: Int,
    val longestStreak: Int,
    val loggedInToday: Boolean,
    val streakBrokenBeforeLogin: Boolean
)

object WibTimeUtils {
    val ZONE_WIB: TimeZone = TimeZone.getTimeZone("Asia/Jakarta")
    private val indonesianLocale: Locale = Locale.forLanguageTag("id-ID")

    fun currentHourWib(
        nowMs: Long = System.currentTimeMillis(),
        timeZone: TimeZone = ZONE_WIB
    ): Int {
        val cal = Calendar.getInstance(timeZone).apply { timeInMillis = nowMs }
        return cal.get(Calendar.HOUR_OF_DAY)
    }

    fun formatWibClockLabel(
        nowMs: Long = System.currentTimeMillis(),
        timeZone: TimeZone = ZONE_WIB
    ): String {
        val fmt = SimpleDateFormat("HH:mm", Locale.US).apply {
            this.timeZone = timeZone
        }
        return "${fmt.format(Date(nowMs))} WIB"
    }

    fun formatWibDateLabel(
        nowMs: Long = System.currentTimeMillis(),
        timeZone: TimeZone = ZONE_WIB
    ): String {
        val dateFormat = SimpleDateFormat("EEEE, d MMMM yyyy", indonesianLocale).apply {
            this.timeZone = timeZone
        }
        return dateFormat.format(Date(nowMs))
            .replaceFirstChar { if (it.isLowerCase()) it.titlecase(indonesianLocale) else it.toString() }
    }

    fun todayIsoWib(
        nowMs: Long = System.currentTimeMillis(),
        timeZone: TimeZone = ZONE_WIB
    ): String {
        val fmt = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply {
            this.timeZone = timeZone
        }
        return fmt.format(Date(nowMs))
    }
}

object GreetingCalculator {

    private val genericNames = setOf(
        "",
        "pendengar sorevia",
        "pengguna sorevia",
        "user",
        "guest"
    )

    fun computeGreeting(
        rawUserName: String?,
        nowMs: Long = System.currentTimeMillis(),
        timeZone: TimeZone = WibTimeUtils.ZONE_WIB
    ): GreetingInfo {
        val hour = WibTimeUtils.currentHourWib(nowMs, timeZone)
        val period = when (hour) {
            in 5..10 -> "Selamat pagi"
            in 11..14 -> "Selamat siang"
            in 15..17 -> "Selamat sore"
            else -> "Selamat malam"
        }

        val cleanedName = rawUserName?.trim().orEmpty()
        val hasPersonalName = cleanedName.isNotBlank() &&
            !genericNames.contains(cleanedName.lowercase(Locale.ROOT))

        val display = if (hasPersonalName) "$period, $cleanedName" else period

        return GreetingInfo(
            timePeriodGreeting = period,
            displayGreeting = display,
            dateLabel = WibTimeUtils.formatWibDateLabel(nowMs, timeZone),
            wibTimeLabel = WibTimeUtils.formatWibClockLabel(nowMs, timeZone)
        )
    }
}

object StreakCalculator {

    fun todayIso(
        nowMs: Long = System.currentTimeMillis(),
        timeZone: TimeZone = WibTimeUtils.ZONE_WIB
    ): String = WibTimeUtils.todayIsoWib(nowMs, timeZone)

    /**
     * Exact calendar-day delta between two YYYY-MM-DD strings without DST distortion.
     */
    fun daysBetweenIso(fromIso: String?, toIso: String): Int? {
        val fromUtcMs = parseIsoDateUtcMidnight(fromIso) ?: return null
        val toUtcMs = parseIsoDateUtcMidnight(toIso) ?: return null
        return ((toUtcMs - fromUtcMs) / 86_400_000L).toInt()
    }

    /**
     * Rules:
     * 1. First login -> streak becomes 1
     * 2. Consecutive calendar day (delta == 1) -> streak + 1
     * 3. Repeat login on same local calendar day (delta == 0) -> unchanged (no double count)
     * 4. Missed >= 1 full calendar day (delta >= 2) -> broken streak resets; on today's login starts at 1
     */
    fun recordDailyLogin(
        previous: StoredStreakSnapshot,
        ownerKey: String,
        todayIso: String
    ): StreakCalculationResult {
        val sameOwner = previous.ownerKey == ownerKey && ownerKey.isNotBlank()
        val effectivePrev = if (sameOwner) previous else StoredStreakSnapshot(ownerKey = ownerKey)

        val delta = daysBetweenIso(effectivePrev.lastLoginDate, todayIso)
        val newStreak: Int
        val wasReset: Boolean

        when {
            effectivePrev.lastLoginDate == null || delta == null -> {
                newStreak = 1
                wasReset = false
            }
            delta == 0 -> {
                newStreak = effectivePrev.currentStreak.coerceAtLeast(1)
                wasReset = false
            }
            delta == 1 -> {
                newStreak = effectivePrev.currentStreak.coerceAtLeast(0) + 1
                wasReset = false
            }
            delta < 0 -> {
                // Clock shifted slightly backward across timezones: preserve without double increment
                newStreak = effectivePrev.currentStreak.coerceAtLeast(1)
                wasReset = false
            }
            else -> {
                // Missed at least 1 full calendar day (delta >= 2)
                newStreak = 1
                wasReset = effectivePrev.currentStreak > 0
            }
        }

        val newLongest = maxOf(effectivePrev.longestStreak, newStreak)
        val updatedDates = (effectivePrev.activityDates + todayIso)
            .filter { parseIsoDateUtcMidnight(it) != null }
            .sorted()
            .takeLast(14)
            .toSet()

        return StreakCalculationResult(
            currentStreak = newStreak,
            longestStreak = newLongest,
            lastLoginDate = if (delta != null && delta < 0 && effectivePrev.lastLoginDate != null) {
                effectivePrev.lastLoginDate
            } else {
                todayIso
            },
            activityDates = updatedDates,
            loggedInToday = true,
            streakWasReset = wasReset
        )
    }

    /**
     * Evaluates displayed streak before/without active login:
     * If user skipped >= 1 full calendar day (delta >= 2), effective current streak is 0.
     */
    fun evaluateDisplayStatus(
        currentStreak: Int,
        longestStreak: Int,
        lastLoginDate: String?,
        todayIso: String
    ): EvaluatedDisplayStreak {
        val delta = daysBetweenIso(lastLoginDate, todayIso)
        return when {
            lastLoginDate == null || delta == null -> EvaluatedDisplayStreak(
                effectiveCurrentStreak = 0,
                longestStreak = longestStreak.coerceAtLeast(0),
                loggedInToday = false,
                streakBrokenBeforeLogin = false
            )
            delta == 0 -> EvaluatedDisplayStreak(
                effectiveCurrentStreak = currentStreak.coerceAtLeast(0),
                longestStreak = maxOf(longestStreak, currentStreak),
                loggedInToday = currentStreak > 0,
                streakBrokenBeforeLogin = false
            )
            delta == 1 -> EvaluatedDisplayStreak(
                effectiveCurrentStreak = currentStreak.coerceAtLeast(0),
                longestStreak = maxOf(longestStreak, currentStreak),
                loggedInToday = false,
                streakBrokenBeforeLogin = false
            )
            delta < 0 -> EvaluatedDisplayStreak(
                effectiveCurrentStreak = currentStreak.coerceAtLeast(0),
                longestStreak = maxOf(longestStreak, currentStreak),
                loggedInToday = true,
                streakBrokenBeforeLogin = false
            )
            else -> EvaluatedDisplayStreak(
                effectiveCurrentStreak = 0,
                longestStreak = maxOf(longestStreak, currentStreak),
                loggedInToday = false,
                streakBrokenBeforeLogin = currentStreak > 0
            )
        }
    }

    fun buildLastSevenDays(
        activityDates: Set<String>,
        todayIso: String
    ): List<StreakDayStatus> {
        val todayMs = parseIsoDateUtcMidnight(todayIso) ?: return emptyList()
        val utcFmt = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply {
            timeZone = TimeZone.getTimeZone("UTC")
        }
        val dayNumFmt = SimpleDateFormat("d", Locale.US).apply {
            timeZone = TimeZone.getTimeZone("UTC")
        }
        val cal = Calendar.getInstance(TimeZone.getTimeZone("UTC"))

        return (-6..0).map { offset ->
            val ms = todayMs + offset * 86_400_000L
            cal.timeInMillis = ms
            val iso = utcFmt.format(Date(ms))
            val dayShort = when (cal.get(Calendar.DAY_OF_WEEK)) {
                Calendar.MONDAY -> "Sen"
                Calendar.TUESDAY -> "Sel"
                Calendar.WEDNESDAY -> "Rab"
                Calendar.THURSDAY -> "Kam"
                Calendar.FRIDAY -> "Jum"
                Calendar.SATURDAY -> "Sab"
                else -> "Min"
            }
            StreakDayStatus(
                isoDate = iso,
                dayShortLabel = dayShort,
                dayOfMonth = dayNumFmt.format(Date(ms)),
                isActive = activityDates.contains(iso),
                isToday = offset == 0
            )
        }
    }

    private fun parseIsoDateUtcMidnight(iso: String?): Long? {
        if (iso.isNullOrBlank()) return null
        val cleaned = iso.trim().take(10)
        val match = Regex("^(\\d{4})-(\\d{2})-(\\d{2})$").find(cleaned) ?: return null
        val y = match.groupValues[1].toIntOrNull() ?: return null
        val m = match.groupValues[2].toIntOrNull() ?: return null
        val d = match.groupValues[3].toIntOrNull() ?: return null
        if (m !in 1..12 || d !in 1..31) return null
        return Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
            clear()
            set(y, m - 1, d, 0, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
    }
}
