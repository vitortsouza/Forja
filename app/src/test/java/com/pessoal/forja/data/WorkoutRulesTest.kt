package com.pessoal.forja.data

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class WorkoutRulesTest {

    @Test
    fun completesAtEightyPercentOfWorkSets() {
        assertFalse(WorkoutRules.isComplete(workSetsDone = 7, workSetsTotal = 10))
        assertTrue(WorkoutRules.isComplete(workSetsDone = 8, workSetsTotal = 10))
    }

    @Test
    fun singleWorkSetNeedsOneDone() {
        assertFalse(WorkoutRules.isComplete(workSetsDone = 0, workSetsTotal = 1))
        assertTrue(WorkoutRules.isComplete(workSetsDone = 1, workSetsTotal = 1))
    }

    @Test
    fun emptyPlanDoesNotCompleteWithZeroSets() {
        assertFalse(WorkoutRules.isComplete(workSetsDone = 0, workSetsTotal = 0))
    }

    @Test
    fun weekAdvancesOnlyWhenAllDaysAreDone() {
        assertFalse(WorkoutRules.shouldAdvanceWeek(completedDays = 2, daysInPlan = 3))
        assertTrue(WorkoutRules.shouldAdvanceWeek(completedDays = 3, daysInPlan = 3))
        assertFalse(WorkoutRules.shouldAdvanceWeek(completedDays = 0, daysInPlan = 0))
    }

    @Test
    fun canRestartWeekOnlyWhenThereIsProgress() {
        assertFalse(WorkoutRules.canRestartWeek(completedDays = 0, daysInPlan = 3))
        assertTrue(WorkoutRules.canRestartWeek(completedDays = 1, daysInPlan = 3))
        assertFalse(WorkoutRules.canRestartWeek(completedDays = 2, daysInPlan = 0))
    }
}
