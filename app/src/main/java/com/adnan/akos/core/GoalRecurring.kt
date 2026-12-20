package com.adnan.akos.core

import org.json.JSONObject
import java.math.BigDecimal
import java.math.RoundingMode
import java.time.LocalDate

/**
 * Explicit measurable recurring target for a numeric goal, stored as JSON in goals.recurring_target_json,
 * for example {"frequency":"WEEKLY","target":30}. A goal only ever has a streak when this parses to a
 * supported frequency and an amount greater than 0.
 */
data class RecurringTarget(val frequency: String, val target: Double) {
    /** Canonical JSON form, e.g. {"frequency":"WEEKLY","target":30}. */
    fun json(): String = JSONObject().put("frequency", frequency).put("target", target).toString()

    val periodUnit: String get() = goalPeriodUnit(frequency)
    val periodUnitPlural: String get() = goalPeriodUnitPlural(frequency)

    companion object {
        val FREQUENCIES: List<String> = listOf("DAILY", "WEEKLY", "MONTHLY")
        const val MAX_TARGET = 1_000_000_000.0

        /** Returns a valid target, or null when the frequency is unsupported or the amount is not a finite number greater than 0. */
        fun of(frequency: String?, target: Double?): RecurringTarget? {
            val f = frequency?.trim()?.uppercase() ?: return null
            if (f !in FREQUENCIES) return null
            if (target == null || !target.isFinite() || target <= 0.0 || target > MAX_TARGET) return null
            return RecurringTarget(f, target)
        }

        /** Parses stored JSON defensively; anything missing, malformed or out of range yields null (no target, no streak). */
        fun parse(raw: String?): RecurringTarget? {
            if (raw.isNullOrBlank()) return null
            return try {
                val o = JSONObject(raw)
                of(o.optString("frequency", ""), o.optDouble("target", Double.NaN))
            } catch (_: Exception) {
                null
            }
        }
    }
}

/** One local day's logged increase for a goal. goal_progress_log keeps one summed row per goal and local date. */
data class GoalProgressEntry(val localDate: String, val delta: Double, val valueAfter: Double? = null)

/**
 * Streak for a goal that has an explicit measurable recurring target. The unit is the target's period (day, week or month).
 *
 * [current] counts consecutive met periods ending with the current period when it is met. When the current period is
 * not met yet it is treated as still in progress and does not break the streak, so counting starts from the previous
 * period instead. [longest] and [totalPeriods] consider every met period on record. [recentMet] and [ratePercent]
 * cover the last 7 periods ending with the current period.
 */
data class GoalStreak(
    val current: Int,
    val longest: Int,
    val totalPeriods: Int,
    val recentMet: Int,
    val ratePercent: Int,
    val currentPeriodAmount: Double,
    val currentPeriodStart: String,
    val currentPeriodMet: Boolean,
    val frequency: String,
    val target: Double,
) {
    val periodUnit: String get() = goalPeriodUnit(frequency)
    val periodUnitPlural: String get() = goalPeriodUnitPlural(frequency)
    val thisPeriodLabel: String get() = when (frequency) { "DAILY" -> "today"; "WEEKLY" -> "this week"; "MONTHLY" -> "this month"; else -> "this period" }
    val totalPeriodsLabel: String get() = "$totalPeriods ${if (totalPeriods == 1) "period" else "periods"}"
    val summary: String get() = "Current $current · Longest $longest · Total $totalPeriodsLabel"
    val rateLabel: String get() = "$recentMet of the last 7 $periodUnitPlural met"
}

internal fun goalPeriodUnit(frequency: String): String = when (frequency) { "DAILY" -> "day"; "WEEKLY" -> "week"; "MONTHLY" -> "month"; else -> "period" }
internal fun goalPeriodUnitPlural(frequency: String): String = when (frequency) { "DAILY" -> "days"; "WEEKLY" -> "weeks"; "MONTHLY" -> "months"; else -> "periods" }

/** Formats a recurring target or logged amount without trailing zeros, to at most four decimal places: 30.0 -> "30", 2.5 -> "2.5". */
fun formatGoalAmount(value: Double): String {
    if (!value.isFinite()) return "0"
    return BigDecimal.valueOf(value).setScale(4, RoundingMode.HALF_UP).stripTrailingZeros().toPlainString()
}

/** Start date of the period containing [date], or null for an unsupported frequency. Weeks honour the app's week-start setting. */
fun goalPeriodStart(date: LocalDate, frequency: String, weekStart: String = "MONDAY"): LocalDate? = when (frequency) {
    "DAILY" -> date
    "WEEKLY" -> D.isoWeekStart(date, weekStart)
    "MONTHLY" -> date.withDayOfMonth(1)
    else -> null
}

/** Stable local key for the period containing [date] (its start date as YYYY-MM-DD), or null for an unsupported frequency. */
fun goalPeriodKey(date: LocalDate, frequency: String, weekStart: String = "MONDAY"): String? = goalPeriodStart(date, frequency, weekStart)?.toString()

/** The period immediately before [periodStart] for the same frequency. */
fun previousGoalPeriod(periodStart: LocalDate, frequency: String): LocalDate = when (frequency) {
    "DAILY" -> periodStart.minusDays(1)
    "WEEKLY" -> periodStart.minusWeeks(1)
    "MONTHLY" -> periodStart.minusMonths(1)
    else -> periodStart
}

/** The period immediately after [periodStart] for the same frequency. */
fun nextGoalPeriod(periodStart: LocalDate, frequency: String): LocalDate = when (frequency) {
    "DAILY" -> periodStart.plusDays(1)
    "WEEKLY" -> periodStart.plusWeeks(1)
    "MONTHLY" -> periodStart.plusMonths(1)
    else -> periodStart
}

// A tiny tolerance so decimal amounts such as 0.1 added three times still reach 0.3.
private const val GOAL_SUM_EPSILON = 1e-9

/**
 * Pure goal streak calculation over logged daily increases.
 *
 * Each period's summed amount is compared with [target]'s amount as it is configured now, so changing a goal's
 * recurring target re-evaluates history without rewriting any logged entry. Entries dated after [today], with a
 * non-positive delta, or with an unparseable date are ignored. [weekStart] follows Settings (MONDAY by default).
 */
fun computeGoalStreak(target: RecurringTarget, entries: List<GoalProgressEntry>, today: LocalDate, weekStart: String = "MONDAY"): GoalStreak {
    val frequency = target.frequency
    val sums = HashMap<LocalDate, Double>()
    entries.forEach { e ->
        val delta = e.delta
        if (!delta.isFinite() || delta <= 0.0) return@forEach
        val date = try { LocalDate.parse(e.localDate.take(10)) } catch (_: Exception) { return@forEach }
        if (date.isAfter(today)) return@forEach
        val period = goalPeriodStart(date, frequency, weekStart) ?: return@forEach
        sums[period] = (sums[period] ?: 0.0) + delta
    }
    fun amount(period: LocalDate): Double = sums[period] ?: 0.0
    fun met(period: LocalDate): Boolean = amount(period) >= target.target - GOAL_SUM_EPSILON

    val todayPeriod = goalPeriodStart(today, frequency, weekStart) ?: today
    var current = 0
    var period = todayPeriod
    // An unmet current period is still in progress: it never breaks the streak, so counting starts from the previous period.
    if (!met(period)) period = previousGoalPeriod(period, frequency)
    while (met(period)) { current++; period = previousGoalPeriod(period, frequency) }

    var longest = 0; var run = 0; var total = 0
    var previousMet: LocalDate? = null
    for (p in sums.keys.filter { met(it) }.sorted()) {
        total++
        val prev = previousMet
        run = if (prev != null && nextGoalPeriod(prev, frequency) == p) run + 1 else 1
        if (run > longest) longest = run
        previousMet = p
    }

    var recentMet = 0
    var cursor = todayPeriod
    repeat(7) {
        if (met(cursor)) recentMet++
        cursor = previousGoalPeriod(cursor, frequency)
    }

    return GoalStreak(
        current = current, longest = longest, totalPeriods = total, recentMet = recentMet, ratePercent = recentMet * 100 / 7,
        currentPeriodAmount = amount(todayPeriod), currentPeriodStart = todayPeriod.toString(), currentPeriodMet = met(todayPeriod),
        frequency = frequency, target = target.target,
    )
}

/**
 * Returns null (no streak at all) unless the goal is ACTIVE or ACHIEVED, is a NUMERIC_TARGET goal and carries a valid
 * recurring target. DRAFT, PAUSED and ABANDONED goals never show a goal streak.
 */
fun goalStreakFor(goal: Goal, entries: List<GoalProgressEntry>, today: LocalDate, weekStart: String = "MONDAY"): GoalStreak? {
    if (goal.lifecycleState != "ACTIVE" && goal.lifecycleState != "ACHIEVED") return null
    if (goal.progressType != "NUMERIC_TARGET") return null
    val target = goal.recurringTarget ?: return null
    return computeGoalStreak(target, entries, today, weekStart)
}
