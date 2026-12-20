package com.adnan.akos.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

/** Pure JVM tests for goal recurring targets, period keys and goal-specific streaks. All dates are fixed. */
class GoalRecurringTest {
    private fun d(iso: String): LocalDate = LocalDate.parse(iso)
    private fun e(date: String, delta: Double) = GoalProgressEntry(date, delta)

    @Test fun periodKeysFollowFrequencyAndWeekStart() {
        val sunday = d("2026-12-20") // Sunday
        assertEquals("2026-12-20", goalPeriodKey(sunday, "DAILY"))
        assertEquals("2026-12-19", goalPeriodKey(d("2026-12-19"), "DAILY"))
        // Monday-start (default), Sunday-start and Saturday-start weeks for the same Sunday.
        assertEquals("2026-12-14", goalPeriodKey(sunday, "WEEKLY", "MONDAY"))
        assertEquals("2026-12-20", goalPeriodKey(sunday, "WEEKLY", "SUNDAY"))
        assertEquals("2026-12-19", goalPeriodKey(sunday, "WEEKLY", "SATURDAY"))
        assertEquals("2026-12-01", goalPeriodKey(sunday, "MONTHLY"))
        assertNull(goalPeriodKey(sunday, "YEARLY"))
        assertNull(goalPeriodStart(sunday, "WEEKLY_TARGET"))
        assertEquals(d("2026-11-01"), previousGoalPeriod(d("2026-12-01"), "MONTHLY"))
        assertEquals(d("2027-01-01"), nextGoalPeriod(d("2026-12-01"), "MONTHLY"))
        assertEquals(d("2026-12-07"), previousGoalPeriod(d("2026-12-14"), "WEEKLY"))
        assertEquals(d("2026-12-21"), nextGoalPeriod(d("2026-12-14"), "WEEKLY"))
        assertEquals(d("2026-12-19"), previousGoalPeriod(d("2026-12-20"), "DAILY"))
        assertEquals(d("2026-12-21"), nextGoalPeriod(d("2026-12-20"), "DAILY"))
    }

    @Test fun dailyPeriodSumsFromSameDayEntriesMeetTarget() {
        val target = RecurringTarget("DAILY", 10.0)
        val today = d("2026-12-20")
        val entries = listOf(
            e("2026-12-18", 4.0), e("2026-12-18", 6.0), // 10: met, reaches the target exactly
            e("2026-12-19", 9.0),                        // 9: not met
            e("2026-12-20", 12.0),                       // 12: met
        )
        val st = computeGoalStreak(target, entries, today)
        assertEquals(1, st.current)
        assertEquals(1, st.longest)
        assertEquals(2, st.totalPeriods)
        assertEquals(12.0, st.currentPeriodAmount, 0.0001)
        assertEquals("2026-12-20", st.currentPeriodStart)
        assertTrue(st.currentPeriodMet)
        // Last 7 days (14..20) met on the 18th and 20th only.
        assertEquals(2, st.recentMet)
        assertEquals(28, st.ratePercent)
        assertEquals("Current 1 · Longest 1 · Total 2 periods", st.summary)
    }

    @Test fun weeklyCurrentStreakKeepsPreviousWeeksWhileCurrentWeekIsUnmet() {
        val target = RecurringTarget("WEEKLY", 30.0)
        val today = d("2026-12-20") // Sunday, the last day of the Monday-start week 14..20 December
        val entries = listOf(
            e("2026-11-30", 10.0), e("2026-12-06", 20.0),  // week of 30 Nov: 30, met
            e("2026-12-07", 15.0), e("2026-12-13", 15.0),  // week of 7 Dec: 30, met
            e("2026-12-14", 5.0), e("2026-12-20", 7.0),    // current week of 14 Dec: 12, not met yet
        )
        val st = computeGoalStreak(target, entries, today, "MONDAY")
        // The current week is still in progress, so the streak is the two completed weeks before it.
        assertEquals(2, st.current)
        assertEquals(2, st.longest)
        assertEquals(2, st.totalPeriods)
        assertEquals(12.0, st.currentPeriodAmount, 0.0001)
        assertEquals("2026-12-14", st.currentPeriodStart)
        assertFalse(st.currentPeriodMet)
        assertEquals(2, st.recentMet)
        assertEquals(28, st.ratePercent)
        assertEquals("Current 2 · Longest 2 · Total 2 periods", st.summary)

        // The same entries on a Sunday-start calendar regroup differently:
        // week 29 Nov = 10 (unmet), week 6 Dec = 20 + 15 = 35 (met), week 13 Dec = 15 + 5 = 20 (unmet), week 20 Dec = 7 (unmet).
        val sundayStart = computeGoalStreak(target, entries, today, "SUNDAY")
        assertEquals(0, sundayStart.current)
        assertEquals(1, sundayStart.longest)
        assertEquals(1, sundayStart.totalPeriods)
        assertEquals("2026-12-20", sundayStart.currentPeriodStart)
        assertEquals(7.0, sundayStart.currentPeriodAmount, 0.0001)

        // Adding 18 more in the current week reaches 30, so the current week now counts as well.
        val met = computeGoalStreak(target, entries + e("2026-12-20", 18.0), today, "MONDAY")
        assertEquals(3, met.current)
        assertEquals(3, met.longest)
        assertEquals(3, met.totalPeriods)
        assertEquals(30.0, met.currentPeriodAmount, 0.0001)
        assertTrue(met.currentPeriodMet)
        assertEquals(3, met.recentMet)
        assertEquals(42, met.ratePercent)
    }

    @Test fun gapsBreakTheStreakAndLongestIsRemembered() {
        val target = RecurringTarget("DAILY", 5.0)
        val today = d("2026-12-20")
        val entries = listOf(
            e("2026-12-09", 5.0), e("2026-12-10", 2.5), e("2026-12-10", 2.5), e("2026-12-11", 6.0), e("2026-12-12", 5.0), // 4 met: 9..12
            e("2026-12-13", 4.9),                                                                                     // 1 short: breaks
            e("2026-12-14", 5.0), e("2026-12-15", 5.0),                                                               // 2 met: 14..15
            // 16 and 17 have no entries at all: a gap of two days
            e("2026-12-18", 5.0), e("2026-12-19", 5.0), e("2026-12-20", 3.0), e("2026-12-20", 2.0),                   // 3 met: 18..20
        )
        val st = computeGoalStreak(target, entries, today)
        assertEquals(3, st.current)
        assertEquals(4, st.longest)
        assertEquals(9, st.totalPeriods)
        assertTrue(st.currentPeriodMet)
        assertEquals(5.0, st.currentPeriodAmount, 0.0001)
        // Last 7 days (14..20) met on 14, 15, 18, 19 and 20.
        assertEquals(5, st.recentMet)
        assertEquals(71, st.ratePercent)
    }

    @Test fun unmetCurrentPeriodDoesNotBreakButAnEarlierGapDoes() {
        val target = RecurringTarget("DAILY", 5.0)
        val today = d("2026-12-20")
        // 18 and 19 met, 20 still in progress with 1: the streak stays at 2.
        val inProgress = computeGoalStreak(target, listOf(e("2026-12-18", 5.0), e("2026-12-19", 5.0), e("2026-12-20", 1.0)), today)
        assertEquals(2, inProgress.current)
        assertEquals(2, inProgress.longest)
        assertEquals(2, inProgress.totalPeriods)
        assertFalse(inProgress.currentPeriodMet)
        assertEquals(1.0, inProgress.currentPeriodAmount, 0.0001)

        // 19 was not met: even though 18 was, the current streak is 0.
        val broken = computeGoalStreak(target, listOf(e("2026-12-18", 5.0), e("2026-12-20", 1.0)), today)
        assertEquals(0, broken.current)
        assertEquals(1, broken.longest)
        assertEquals(1, broken.totalPeriods)
        assertEquals(1, broken.recentMet)

        // No entries at all: zero streak, nothing fabricated.
        val empty = computeGoalStreak(target, emptyList(), today)
        assertEquals(0, empty.current)
        assertEquals(0, empty.longest)
        assertEquals(0, empty.totalPeriods)
        assertEquals(0, empty.recentMet)
        assertEquals(0, empty.ratePercent)
        assertEquals("0 periods", empty.totalPeriodsLabel)
        assertEquals("Current 0 · Longest 0 · Total 0 periods", empty.summary)
    }

    @Test fun monthlyPeriodsFollowCalendarMonths() {
        val target = RecurringTarget("MONTHLY", 100.0)
        val today = d("2026-12-20")
        val entries = listOf(
            e("2026-10-15", 99.0),                         // October: 99, not met
            e("2026-11-05", 60.0), e("2026-11-30", 40.0),  // November: 100, met
            e("2026-12-01", 50.0),                         // December so far: 50, not met yet
        )
        val st = computeGoalStreak(target, entries, today)
        assertEquals(1, st.current) // November counts; December is still in progress
        assertEquals(1, st.longest)
        assertEquals(1, st.totalPeriods)
        assertEquals("2026-12-01", st.currentPeriodStart)
        assertEquals(50.0, st.currentPeriodAmount, 0.0001)
        assertFalse(st.currentPeriodMet)
        assertEquals("Current 1 · Longest 1 · Total 1 period", st.summary)

        // Finishing December makes two consecutive months; October is still the gap before them.
        val done = computeGoalStreak(target, entries + e("2026-12-20", 50.0), today)
        assertEquals(2, done.current)
        assertEquals(2, done.longest)
        assertEquals(2, done.totalPeriods)
        assertTrue(done.currentPeriodMet)

        // Entries dated after today never count yet.
        val future = computeGoalStreak(target, entries + e("2026-12-21", 500.0), today)
        assertEquals(50.0, future.currentPeriodAmount, 0.0001)
        assertFalse(future.currentPeriodMet)
        assertEquals(1, future.current)
    }

    @Test fun deltasAreSummedPerPeriodAndNonPositiveBadOrFutureEntriesAreIgnored() {
        val target = RecurringTarget("DAILY", 10.0)
        val today = d("2026-12-20")
        val entries = listOf(
            e("2026-12-20", 4.0), e("2026-12-20", 6.0),
            e("2026-12-19", 0.0), e("2026-12-19", -3.0), e("2026-12-19", 10.0), // zero and negative deltas add nothing
            e("2026-12-21", 100.0), e("not-a-date", 100.0), e("", 100.0),
        )
        val st = computeGoalStreak(target, entries, today)
        assertEquals(10.0, st.currentPeriodAmount, 0.0001)
        assertTrue(st.currentPeriodMet)
        assertEquals(2, st.current) // 19 and 20 met; invalid rows ignored
        assertEquals(2, st.totalPeriods)
        assertEquals(2, st.longest)
    }

    @Test fun decimalAmountsReachTargetWithTinyRoundingTolerance() {
        val today = d("2026-12-20")
        val met = computeGoalStreak(RecurringTarget("DAILY", 0.3), listOf(e("2026-12-20", 0.1), e("2026-12-20", 0.1), e("2026-12-20", 0.1)), today)
        assertTrue(met.currentPeriodMet)
        assertEquals(1, met.current)
        val short = computeGoalStreak(RecurringTarget("DAILY", 0.31), listOf(e("2026-12-20", 0.1), e("2026-12-20", 0.1), e("2026-12-20", 0.1)), today)
        assertFalse(short.currentPeriodMet)
        assertEquals(0, short.current)
    }

    @Test fun noRecurringTargetOrIneligibleGoalShowsNoStreak() {
        val today = d("2026-12-20")
        val entries = listOf(e("2026-12-20", 50.0))
        val base = Goal(id = "g1", title = "Read", lifecycleState = "ACTIVE", progressType = "NUMERIC_TARGET", targetValue = 500.0, currentValue = 50.0, recurringTarget = null)
        // No explicit recurring target: no streak at all.
        assertNull(goalStreakFor(base, entries, today))
        // A recurring target on a non-numeric goal is ignored.
        assertNull(goalStreakFor(base.copy(progressType = "CHECKLIST", recurringTarget = RecurringTarget("DAILY", 10.0)), entries, today))
        // ACTIVE and ACHIEVED goals with a valid target have a streak.
        val withTarget = base.copy(recurringTarget = RecurringTarget("WEEKLY", 30.0))
        assertNotNull(goalStreakFor(withTarget, entries, today))
        assertNotNull(goalStreakFor(withTarget.copy(lifecycleState = "ACHIEVED"), entries, today))
        // DRAFT, PAUSED and ABANDONED goals never show one.
        listOf("DRAFT", "PAUSED", "ABANDONED").forEach { state ->
            assertNull(state, goalStreakFor(withTarget.copy(lifecycleState = state), entries, today))
        }
        // Even a met target shows nothing once the goal is paused or abandoned.
        val metEntries = listOf(e("2026-12-20", 40.0))
        assertNotNull(goalStreakFor(withTarget, metEntries, today))
        assertNull(goalStreakFor(withTarget.copy(lifecycleState = "PAUSED"), metEntries, today))
        assertNull(goalStreakFor(withTarget.copy(lifecycleState = "ABANDONED"), metEntries, today))
    }

    @Test fun recurringTargetJsonRoundTripsAndRejectsInvalidValues() {
        val rt = RecurringTarget.of("weekly", 30.0)
        assertEquals(RecurringTarget("WEEKLY", 30.0), rt)
        assertEquals("""{"frequency":"WEEKLY","target":30}""", rt!!.json())
        assertEquals(rt, RecurringTarget.parse(rt.json()))
        assertEquals(RecurringTarget("DAILY", 2.5), RecurringTarget.parse("""{"frequency":"DAILY","target":2.5}"""))
        assertEquals(RecurringTarget("MONTHLY", 100.0), RecurringTarget.parse("""{"frequency":"MONTHLY","target":100}"""))

        // Missing, malformed or out-of-range stored values never produce a target (and therefore never a streak).
        listOf(
            null, "", "   ", "not json", "{}", "[]",
            """{"frequency":"WEEKLY"}""",
            """{"frequency":"WEEKLY","target":0}""",
            """{"frequency":"WEEKLY","target":-5}""",
            """{"frequency":"YEARLY","target":10}""",
            """{"frequency":"","target":10}""",
            """{"frequency":"DAILY","target":"abc"}""",
        ).forEach { raw -> assertNull(raw, RecurringTarget.parse(raw)) }

        assertNull(RecurringTarget.of("DAILY", null))
        assertNull(RecurringTarget.of("DAILY", Double.NaN))
        assertNull(RecurringTarget.of("DAILY", Double.POSITIVE_INFINITY))
        assertNull(RecurringTarget.of(null, 5.0))
        assertNull(RecurringTarget.of("DAILY", 0.0))
        assertNull(RecurringTarget.of("DAILY", -1.0))
        assertNull(RecurringTarget.of("DAILY", RecurringTarget.MAX_TARGET + 1.0))
        // A stored target with a zero or negative amount yields no streak from the pure helper either.
        val invalid = Goal(id = "g2", title = "Invalid", lifecycleState = "ACTIVE", progressType = "NUMERIC_TARGET", targetValue = 10.0, recurringTarget = RecurringTarget.parse("""{"frequency":"DAILY","target":0}"""))
        assertNull(goalStreakFor(invalid, listOf(e("2026-12-20", 5.0)), d("2026-12-20")))
    }

    @Test fun changingTheTargetReevaluatesLoggedPeriodsWithoutRewritingThem() {
        val today = d("2026-12-20")
        // Three Monday-start weekly periods with 15 each: weeks of 30 Nov, 7 Dec and 14 Dec (the current week).
        val entries = listOf(e("2026-12-01", 15.0), e("2026-12-08", 15.0), e("2026-12-15", 15.0))
        // Target 30: no week reached it.
        val strict = computeGoalStreak(RecurringTarget("WEEKLY", 30.0), entries, today)
        assertEquals(0, strict.current)
        assertEquals(0, strict.longest)
        assertEquals(0, strict.totalPeriods)
        assertFalse(strict.currentPeriodMet)
        // Lowering the target to 15: every logged week now counts, including the current one.
        val relaxed = computeGoalStreak(RecurringTarget("WEEKLY", 15.0), entries, today)
        assertEquals(3, relaxed.current)
        assertEquals(3, relaxed.longest)
        assertEquals(3, relaxed.totalPeriods)
        assertTrue(relaxed.currentPeriodMet)
        // Raising it to 20 again: the same rows no longer meet the target.
        val raised = computeGoalStreak(RecurringTarget("WEEKLY", 20.0), entries, today)
        assertEquals(0, raised.current)
        assertEquals(0, raised.totalPeriods)
        // Switching frequency regroups the same rows by day: each 15 reaches a daily target of 10, and the days are not consecutive.
        val daily = computeGoalStreak(RecurringTarget("DAILY", 10.0), entries, today)
        assertEquals(3, daily.totalPeriods)
        assertEquals(1, daily.longest)
        // The logged entries themselves are untouched by any recalculation.
        assertEquals(listOf(15.0, 15.0, 15.0), entries.map { it.delta })
    }

    @Test fun amountsAndPeriodUnitsFormatForDisplay() {
        assertEquals("30", formatGoalAmount(30.0))
        assertEquals("2.5", formatGoalAmount(2.5))
        assertEquals("0.25", formatGoalAmount(0.25))
        assertEquals("12.3457", formatGoalAmount(12.34567))
        assertEquals("0", formatGoalAmount(0.0))
        val st = computeGoalStreak(RecurringTarget("WEEKLY", 30.0), listOf(e("2026-12-20", 12.0)), d("2026-12-20"))
        assertEquals("week", st.periodUnit)
        assertEquals("weeks", st.periodUnitPlural)
        assertEquals("this week", st.thisPeriodLabel)
        assertEquals("0 of the last 7 weeks met", st.rateLabel) // 12 of 30: nothing met yet
        val metWeek = computeGoalStreak(RecurringTarget("WEEKLY", 30.0), listOf(e("2026-12-20", 30.0)), d("2026-12-20"))
        assertEquals("1 of the last 7 weeks met", metWeek.rateLabel)
        assertEquals("week", RecurringTarget("WEEKLY", 30.0).periodUnit)
    }
}
