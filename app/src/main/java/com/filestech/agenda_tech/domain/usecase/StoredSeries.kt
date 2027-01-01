package com.filestech.agenda_tech.domain.usecase

import com.filestech.agenda_tech.domain.model.Event

/**
 * True when a re-import must leave [stored] exactly as it is: the incoming copy repeats by a rule this
 * app cannot reproduce, so it would arrive as its first date only, and the row it would update is a series.
 *
 * Updating it would turn the series into a single event — its cancelled occurrences gone, and the
 * occurrences moved in this app (rows pointing at it through `recurrenceParentId`) orphaned. Nothing
 * undoes that. So the row is not touched at all, not even its title, and the import counts it with the
 * other first-date-only events, which is what tells the user.
 *
 * One answer for both imports (`.ics` and device calendar): two paths that update by identity must not
 * disagree about when not to.
 */
internal fun keepsStoredSeries(stored: Event, incomingFirstDateOnly: Boolean): Boolean =
    incomingFirstDateOnly && stored.recurrence != null

/**
 * This incoming series with the dates [stored] leaves out left out too. An occurrence deleted in the app, or
 * moved there, is an exclusion on the stored series and nothing the source knows about: taking the source's
 * rule as it comes brought the deleted one back, and drew the moved one twice.
 *
 * For the device import alone: an `.ics` file is a copy the user chooses to read, and its rule is the answer.
 *
 * Two limits, both on the side of leaving a date out: one the source excluded then put back stays excluded,
 * the stored list not saying who excluded what; and a series moved to another time at the source no longer
 * has the excluded instants, so its deleted occurrences come back at the new time.
 */
internal fun Event.keepingExclusionsOf(stored: Event?): Event {
    val incoming = recurrence ?: return this
    val kept = stored?.recurrence?.exDatesUtcMillis.orEmpty()
    return copy(recurrence = incoming.copy(exDatesUtcMillis = (incoming.exDatesUtcMillis + kept).distinct()))
}
