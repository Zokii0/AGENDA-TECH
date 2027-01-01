package com.filestech.agenda_tech.data.local.db.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey

/**
 * An event the device import must not bring back: it came from the device calendar behind [calendarId], and
 * the user has since deleted it, or moved it to another calendar.
 *
 * Only the source's identifier is kept — no title, no date, nothing of what the event said. It goes with the
 * imported calendar (ON DELETE CASCADE), which is what makes "Delete previously imported calendars" a clean
 * start.
 */
@Entity(
    tableName = "removed_imports",
    primaryKeys = ["calendar_id", "source_uid"],
    foreignKeys = [
        ForeignKey(
            entity = CalendarEntity::class,
            parentColumns = ["id"],
            childColumns = ["calendar_id"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
)
data class RemovedImportEntity(
    @ColumnInfo(name = "calendar_id") val calendarId: Long,
    @ColumnInfo(name = "source_uid") val sourceUid: String,
)
