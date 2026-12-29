package com.yash.futureyou

import com.yash.futureyou.presentation.components.CompanionMood
import com.yash.futureyou.presentation.components.CompanionRiveContract
import org.junit.Assert.assertEquals
import org.junit.Test

class CompanionRiveContractTest {

    @Test
    fun contractNamesMatchTheRiveEditorExportChecklist() {
        assertEquals("noor_companion", CompanionRiveContract.RAW_RESOURCE_NAME)
        assertEquals("raw", CompanionRiveContract.RAW_RESOURCE_TYPE)
        assertEquals("NoorStateMachine", CompanionRiveContract.STATE_MACHINE_NAME)
        assertEquals("mood", CompanionRiveContract.INPUT_MOOD)
        assertEquals("audioLevel", CompanionRiveContract.INPUT_AUDIO_LEVEL)
        assertEquals("isDark", CompanionRiveContract.INPUT_IS_DARK)
    }

    @Test
    fun everyCompanionMoodHasAStableUniqueRiveMoodNumber() {
        val allMoods = CompanionMood.entries
        val values = allMoods.associateWith(CompanionRiveContract::moodValue)

        assertEquals(allMoods.size, values.values.toSet().size)
        assertEquals(0f, values.getValue(CompanionMood.IDLE), 0f)
        assertEquals(1f, values.getValue(CompanionMood.WELCOMING), 0f)
        assertEquals(2f, values.getValue(CompanionMood.LISTENING), 0f)
        assertEquals(3f, values.getValue(CompanionMood.THINKING), 0f)
        assertEquals(4f, values.getValue(CompanionMood.THOUGHTFUL), 0f)
        assertEquals(5f, values.getValue(CompanionMood.EMPATHETIC), 0f)
        assertEquals(6f, values.getValue(CompanionMood.WAITING), 0f)
        assertEquals(7f, values.getValue(CompanionMood.SPEAKING), 0f)
        assertEquals(8f, values.getValue(CompanionMood.CELEBRATING), 0f)
        assertEquals(9f, values.getValue(CompanionMood.ENCOURAGING), 0f)
        assertEquals(10f, values.getValue(CompanionMood.PAUSED), 0f)
        assertEquals(11f, values.getValue(CompanionMood.ERROR), 0f)
        assertEquals(12f, values.getValue(CompanionMood.SERIOUS), 0f)
        assertEquals(13f, values.getValue(CompanionMood.DISAPPOINTED), 0f)
    }

    @Test
    fun audioLevelScalesToZeroThroughOneHundredAndClampsOutOfRangeInput() {
        assertEquals(0f, CompanionRiveContract.audioLevelValue(-0.5f), 0f)
        assertEquals(0f, CompanionRiveContract.audioLevelValue(0f), 0f)
        assertEquals(25f, CompanionRiveContract.audioLevelValue(0.25f), 0.0001f)
        assertEquals(100f, CompanionRiveContract.audioLevelValue(1f), 0f)
        assertEquals(100f, CompanionRiveContract.audioLevelValue(1.5f), 0f)
    }
}
