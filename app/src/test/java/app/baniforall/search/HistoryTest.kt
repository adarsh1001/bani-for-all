package app.baniforall.search

import app.baniforall.TestData
import app.baniforall.data.HistoryEntry
import app.baniforall.data.HistoryRepository
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** Search's Recent: shabads opened, most recent first, no repeats, at most 10. */
@RunWith(RobolectricTestRunner::class)
class HistoryTest {
    @Test
    fun `recent keeps the latest 10 opened shabads, moving a reopened one to the top`() = runBlocking {
        val history = HistoryRepository(TestData.context)
        history.clear()
        for (i in 1..12) history.recordOpened("S$i", "L$i")
        history.recordOpened("S5", "L5b") // reopened from another line
        val entries = history.entries.first()
        assertEquals(10, entries.size)
        assertEquals(HistoryEntry("S5", "L5b"), entries.first())
        assertEquals(listOf("S5", "S12", "S11", "S10", "S9", "S8", "S7", "S6", "S4", "S3"), entries.map { it.shabadId })
        history.clear()
        assertEquals(emptyList<HistoryEntry>(), history.entries.first())
    }
}
