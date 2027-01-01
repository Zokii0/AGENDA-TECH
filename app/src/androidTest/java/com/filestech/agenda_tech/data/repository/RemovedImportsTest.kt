package com.filestech.agenda_tech.data.repository

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.filestech.agenda_tech.data.local.db.AppDatabase
import com.filestech.agenda_tech.domain.model.Calendar
import com.filestech.agenda_tech.domain.model.DeletedEvents
import com.filestech.agenda_tech.domain.model.Event
import com.filestech.agenda_tech.domain.model.RecurrenceFreq
import com.filestech.agenda_tech.domain.model.RecurrenceRule
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/**
 * What the device import must not bring back (issue #110), on a real Room database: which deletions are
 * recorded, which are not, and what lifts the record. The unit tests hold the import's side of it.
 *
 * `{ runBlocking { … } }` and returns Unit — JUnit 4 rejects a class whose test methods return a value.
 */
@RunWith(AndroidJUnit4::class)
class RemovedImportsTest {

    private lateinit var db: AppDatabase
    private lateinit var events: EventRepositoryImpl
    private lateinit var deletions: DeletionRepositoryImpl
    private lateinit var calendars: CalendarRepositoryImpl

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java).build()
        events = EventRepositoryImpl(db, db.eventDao(), Dispatchers.IO)
        deletions = DeletionRepositoryImpl(db, db.eventDao(), db.reminderDao(), Dispatchers.IO)
        calendars = CalendarRepositoryImpl(db.calendarDao(), Dispatchers.IO)
        runBlocking {
            calendars.upsert(Calendar(id = OWN, name = "Perso", isDefault = true))
            calendars.upsert(Calendar(id = IMPORTED, name = "Fériés", sourceId = "device:6"))
        }
    }

    @After
    fun tearDown() = db.close()

    private fun event(id: Long, calendarId: Long = IMPORTED, sourceUid: String? = "uid-$id", rule: RecurrenceRule? = null) =
        Event(
            id = id,
            calendarId = calendarId,
            title = "Noël",
            startUtcMillis = START,
            endUtcMillis = START + HOUR,
            timeZoneId = "Europe/Paris",
            recurrence = rule,
            sourceUid = sourceUid,
        )

    private suspend fun seed(vararg rows: Event) = rows.forEach { db.eventDao().insertNew(it.toEntity(0, 0)) }

    @Test
    fun aDeletedImportIsRememberedAndUndoingTheDeletionForgetsIt() {
        runBlocking {
            seed(event(10), event(11))

            events.delete(10)
            assertThat(events.removedImportUids(IMPORTED)).containsExactly("uid-10")

            deletions.restore(DeletedEvents(events = listOf(event(10))))
            assertThat(events.removedImportUids(IMPORTED)).isEmpty()
        }
    }

    @Test
    fun aDeletedSeriesIsRememberedOnceForItsMaster() {
        runBlocking {
            val moved = event(20, sourceUid = null).copy(recurrenceParentId = 10, originalStartUtcMillis = START + WEEK)
            seed(event(10, rule = RecurrenceRule(freq = RecurrenceFreq.WEEKLY)), moved)

            events.deleteSeriesAtomic(10)

            assertThat(events.removedImportUids(IMPORTED)).containsExactly("uid-10")
            assertThat(db.eventDao().count()).isEqualTo(0)
        }
    }

    @Test
    fun nothingIsRememberedOfAnEventTheDeviceImportDidNotBring() {
        runBlocking {
            // Created here, read from a file into an imported calendar, and moved to one of the user's own.
            seed(event(10, sourceUid = null), event(11, sourceUid = "ics:abc@example.com"), event(12, calendarId = OWN))

            listOf(10L, 11L, 12L).forEach { events.delete(it) }

            assertThat(db.backupDao().getRemovedImports()).isEmpty()
        }
    }

    @Test
    fun anImportMovedToAnotherCalendarIsRememberedUntilItIsMovedBack() {
        runBlocking {
            seed(event(10))

            events.upsert(event(10, calendarId = OWN))
            assertThat(events.removedImportUids(IMPORTED)).containsExactly("uid-10")
            assertThat(events.removedImportUids(OWN)).isEmpty()

            events.upsert(event(10))
            assertThat(db.backupDao().getRemovedImports()).isEmpty()
        }
    }

    @Test
    fun savingAnImportWhereItIsRemembersNothing() {
        runBlocking {
            seed(event(10))

            events.upsert(event(10).copy(title = "Renommé"))

            assertThat(db.backupDao().getRemovedImports()).isEmpty()
        }
    }

    @Test
    fun clearingTheImportedCalendarsIsACleanStart() {
        runBlocking {
            seed(event(10))
            events.delete(10)

            calendars.deleteImported()

            assertThat(db.backupDao().getRemovedImports()).isEmpty()
        }
    }

    @Test
    fun aRestoreReplacesWhatWasRememberedAndDropsACalendarTheFileDoesNotHold() {
        runBlocking {
            val backups = BackupRepositoryImpl(db, db.backupDao(), db.reminderDao(), Dispatchers.IO)
            seed(event(10))
            events.delete(10)

            backups.replaceAll(
                calendars = listOf(Calendar(id = IMPORTED, name = "Fériés", sourceId = "device:6")),
                events = emptyList(),
                remindersByEventId = emptyMap(),
                removedImportsByCalendarId = mapOf(IMPORTED to setOf("a", "b"), 99L to setOf("c")),
            )

            assertThat(backups.removedImportsByCalendarId()).containsExactly(IMPORTED, setOf("a", "b"))
        }
    }

    private companion object {
        const val OWN = 1L
        const val IMPORTED = 2L
        const val HOUR = 3_600_000L
        const val WEEK = 7 * 24 * HOUR
        const val START = 1_790_000_000_000L
    }
}
