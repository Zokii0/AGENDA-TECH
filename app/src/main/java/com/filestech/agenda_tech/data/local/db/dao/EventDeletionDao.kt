package com.filestech.agenda_tech.data.local.db.dao

import androidx.room.Query
import androidx.room.Transaction
import com.filestech.agenda_tech.domain.ics.ICS_SOURCE_PREFIX

/**
 * The deletion of an event and what is remembered of it (`removed_imports`, see `RemovedImportEntity`), kept
 * side by side so that neither is written without the other. Part of [EventDao].
 */
interface EventDeletionDao {

    /**
     * Deletes an event, and remembers it if it came from a device calendar: the next import would otherwise
     * find no row under its identifier and add it again. Here, and not in the callers, so that every way an
     * event is deleted goes through it.
     */
    @Transaction
    suspend fun delete(id: Long) {
        rememberRemovedImport(id)
        deleteRow(id)
    }

    @Query("DELETE FROM events WHERE id = :id")
    suspend fun deleteRow(id: Long)

    /**
     * Notes that the event [id] is leaving its calendar for good, before it does. Nothing is written for an
     * event the device import did not bring: one created here, or come from an `.ics` file — importing that
     * file again is asking for its events.
     */
    @Query(
        """
        INSERT OR IGNORE INTO removed_imports (calendar_id, source_uid)
        SELECT e.calendar_id, e.source_uid FROM events e
        JOIN calendars c ON c.id = e.calendar_id
        WHERE e.id = :id
          AND c.source_id IS NOT NULL
          AND e.source_uid IS NOT NULL
          AND e.source_uid NOT LIKE '$ICS_SOURCE_PREFIX%'
        """,
    )
    suspend fun rememberRemovedImport(id: Long)

    /** The event is back in [calendarId] (an undo, or moved back): the import may update it again. */
    @Query("DELETE FROM removed_imports WHERE calendar_id = :calendarId AND source_uid = :sourceUid")
    suspend fun forgetRemovedImport(calendarId: Long, sourceUid: String)

    /** The source identifiers the import of [calendarId] must leave out. */
    @Query("SELECT source_uid FROM removed_imports WHERE calendar_id = :calendarId")
    suspend fun removedImportUids(calendarId: Long): List<String>
}
