package com.pessoal.forja.data

import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ProgressionRulesTest {

    @Test
    fun suggestsIncreaseAtTopOfRange() {
        val suggestion = ProgressionRules.suggestion(40.0, 12, "8-12", "reps_weight")
        assertTrue(suggestion != null && suggestion.contains("42.5"))
    }

    @Test
    fun doesNotSuggestBelowTopOfRange() {
        assertNull(ProgressionRules.suggestion(40.0, 9, "8-12", "reps_weight"))
    }

    @Test
    fun ignoresTimeAndBodyweightExercises() {
        assertNull(ProgressionRules.suggestion(0.0, 20, "10-20", "reps_weight"))
        assertNull(ProgressionRules.suggestion(40.0, 30, "30-60", "time"))
    }
}
