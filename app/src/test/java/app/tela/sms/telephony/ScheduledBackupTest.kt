package app.tela.sms.telephony

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ScheduledBackupTest {

    private fun file(name: String, modified: Long) = ScheduledBackup.BackupFile(name, modified)

    @Test
    fun `retention keeps the newest files and lists the rest as stale`() {
        val files = listOf(
            file("a.tela", 100L),
            file("b.tela", 300L),
            file("c.tela", 200L),
            file("d.tela", 400L),
            file("e.tela", 500L),
        )
        val (keep, stale) = ScheduledBackup.retentionPlan(files, keep = 3)
        assertEquals(listOf("e.tela", "d.tela", "b.tela"), keep.map { it.name })
        assertEquals(listOf("c.tela", "a.tela"), stale.map { it.name })
    }

    @Test
    fun `retention deletes nothing when the list fits`() {
        val files = listOf(file("a.tela", 100L), file("b.tela", 200L))
        val (keep, stale) = ScheduledBackup.retentionPlan(files, keep = 3)
        assertEquals(2, keep.size)
        assertTrue(stale.isEmpty())
    }

    @Test
    fun `zero keep deletes nothing`() {
        val files = listOf(file("a.tela", 100L), file("b.tela", 200L), file("c.tela", 300L))
        val (keep, stale) = ScheduledBackup.retentionPlan(files, keep = 0)
        assertEquals(3, keep.size)
        assertTrue(stale.isEmpty())
    }

    @Test
    fun `retention output is sorted newest first`() {
        val files = listOf(
            file("x", 10L), file("y", 90L), file("z", 50L),
            file("w", 80L), file("v", 20L), file("u", 70L), file("t", 60L), file("s", 30L),
        )
        val (keep, stale) = ScheduledBackup.retentionPlan(files, keep = 3)
        assertEquals(listOf("y", "w", "u"), keep.map { it.name })
        assertEquals(listOf("t", "z", "s", "v", "x"), stale.map { it.name })
    }
}