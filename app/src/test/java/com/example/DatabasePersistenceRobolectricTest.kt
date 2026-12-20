package com.example

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.GutUlcerDatabase
import com.example.data.model.BowelPreset
import com.example.data.model.UlcerFollowUpStatus
import com.example.data.repository.HealthRepository
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class DatabasePersistenceRobolectricTest {

    private lateinit var db: GutUlcerDatabase
    private lateinit var repo: HealthRepository

    @Before
    fun setup() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(context, GutUlcerDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        repo = HealthRepository(db)
    }

    @After
    fun teardown() {
        db.close()
    }

    @Test
    fun `multiple bowel movements and individual ulcer healing persist distinctly`() = runBlocking {
        repo.logBowelPreset("2026-12-10", "MORNING", BowelPreset.NORMAL)
        repo.logBowelPreset("2026-12-10", "AFTERNOON", BowelPreset.SMALL_INCOMPLETE)
        repo.logBowelPreset("2026-12-11", "NIGHT", BowelPreset.NO_BM)

        val ulcerA = repo.addNewUlcer("INNER_LOWER_LIP", "2026-12-10", 3.5, 5, "MODERATE", "Lip ulcer", null)
        val ulcerB = repo.addNewUlcer("TONGUE", "2026-12-12", 2.0, 4, "MILD", "Side tongue", null)

        // Heal Ulcer A while Ulcer B remains active
        repo.logUlcerFollowUp(ulcerA, "2026-12-15", UlcerFollowUpStatus.HEALED, 0, 0.0, "Closed")
        repo.logUlcerFollowUp(ulcerB, "2026-12-15", UlcerFollowUpStatus.WORSE, 7, 3.0, "More sore")

        val snap = repo.getSnapshot()
        assertEquals(3, snap.bowelEntries.size)
        assertEquals(2, snap.ulcers.size)
        val a = snap.ulcers.first { it.id == ulcerA }
        val b = snap.ulcers.first { it.id == ulcerB }
        assertEquals("Ulcer A", a.code)
        assertEquals("Ulcer B", b.code)
        assertFalse(a.isActive)
        assertEquals("2026-12-15", a.healedDateIso)
        assertTrue(b.isActive)
        assertEquals(7, b.currentPain)
    }

    @Test
    fun `evening check-in does not overwrite detailed bowel entries`() = runBlocking {
        repo.logBowelPreset("2026-12-14", "MORNING", BowelPreset.HARD_DIFFICULT)
        repo.saveEveningCheckIn("2026-12-14", "NO_BM", "WORSENED", "DIETARY_CHANGE", "Late dinner")

        val snap = repo.getSnapshot()
        assertEquals(1, snap.bowelEntries.size)
        assertFalse(snap.bowelEntries.first().isNoBm)
        assertEquals(1, snap.dailyUlcerLogs.size)
        assertTrue(snap.dailyUlcerLogs.first().fromEveningCheckIn)
    }

    @Test
    fun `json backup round trip restores all tables accurately`() = runBlocking {
        repo.logBowelPreset("2026-12-10", "MORNING", BowelPreset.NORMAL, notes = "Note, with \"comma\"")
        repo.addNewUlcer("INNER_LOWER_LIP", "2026-12-10", 3.0, 4, "MILD", "Test", null)
        val original = repo.getSnapshot()
        val json = com.example.export.BackupManager.serialize(original)
        val restored = com.example.export.BackupManager.deserialize(json)
        repo.clearAllData()
        repo.replaceAllData(restored)

        val afterRestore = repo.getSnapshot()
        assertEquals(1, afterRestore.bowelEntries.size)
        assertEquals("Note, with \"comma\"", afterRestore.bowelEntries.first().notes)
        assertEquals(1, afterRestore.ulcers.size)
        assertEquals("Ulcer A", afterRestore.ulcers.first().code)
    }
}
