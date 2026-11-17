package com.kkc.sheettracker.ui.detail

import com.kkc.sheettracker.data.models.StatusCounts
import org.junit.Assert.assertEquals
import org.junit.Test

class JobDetailMaterialRowsTest {

    @Test
    fun `untouched material is not started`() {
        assertEquals(JobDetailGroup.NOT_STARTED, jobDetailGroupOf(StatusCounts(total = 6, notStarted = 6)))
    }

    @Test
    fun `any completed bad skipped or renested sheet puts a material in progress`() {
        assertEquals(JobDetailGroup.IN_PROGRESS, jobDetailGroupOf(StatusCounts(total = 18, complete = 6, notStarted = 12)))
        assertEquals(JobDetailGroup.IN_PROGRESS, jobDetailGroupOf(StatusCounts(total = 4, bad = 1, notStarted = 3)))
        assertEquals(JobDetailGroup.IN_PROGRESS, jobDetailGroupOf(StatusCounts(total = 4, skipped = 1, notStarted = 3)))
    }

    @Test
    fun `complete plus renested covering every sheet is done`() {
        assertEquals(JobDetailGroup.DONE, jobDetailGroupOf(StatusCounts(total = 5, complete = 5)))
        assertEquals(JobDetailGroup.DONE, jobDetailGroupOf(StatusCounts(total = 5, complete = 3, reNested = 2)))
    }

    @Test
    fun `empty material is never shown as done`() {
        assertEquals(JobDetailGroup.NOT_STARTED, jobDetailGroupOf(StatusCounts(total = 0)))
    }

    @Test
    fun `groups keep open work first`() {
        assertEquals(
            listOf(JobDetailGroup.IN_PROGRESS, JobDetailGroup.NOT_STARTED, JobDetailGroup.DONE),
            JobDetailGroup.entries.toList()
        )
    }

    @Test
    fun `mix named after its material collapses to MIX`() {
        assertEquals("MIX", jobDetailMixChipLabel("19mm Pre_FinishedMix", "19mm Pre_Finished"))
        assertEquals("MIX", jobDetailMixChipLabel("19mm Pre_Finished Mix", "19mm Pre_Finished"))
    }

    @Test
    fun `numbered or unrelated mixes keep their distinguishing name`() {
        assertEquals("Mix2", jobDetailMixChipLabel("1_2 Baltic BirchMix2", "1_2 Baltic Birch"))
        assertEquals("Rush run", jobDetailMixChipLabel("Rush run", "1_4 MDF"))
    }
}
