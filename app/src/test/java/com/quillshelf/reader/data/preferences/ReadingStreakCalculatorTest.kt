package com.quillshelf.reader.data.preferences

import org.junit.Assert.assertEquals
import org.junit.Test

class ReadingStreakCalculatorTest {

    @Test
    fun `first reading session starts streak at 1`() {
        assertEquals(1, ReadingStreakCalculator.updateStreak(0, null, 20000L))
    }

    @Test
    fun `same day reading keeps current streak`() {
        assertEquals(4, ReadingStreakCalculator.updateStreak(4, 20000L, 20000L))
    }

    @Test
    fun `consecutive day reading increments streak`() {
        assertEquals(5, ReadingStreakCalculator.updateStreak(4, 20000L, 20001L))
    }

    @Test
    fun `gap larger than one day resets streak to 1`() {
        assertEquals(1, ReadingStreakCalculator.updateStreak(4, 20000L, 20003L))
    }
}
