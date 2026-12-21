package bilboka.core.book

import bilboka.core.book.domain.BookEntry
import bilboka.core.book.domain.sort
import org.jetbrains.exposed.v1.jdbc.SizedIterable
import java.time.Duration
import java.time.LocalDate
import java.time.LocalDateTime
import kotlin.math.abs

fun Collection<BookEntry>.entryClosestTo(
    targetTime: LocalDateTime,
    filter: ((entry: BookEntry) -> Boolean)? = { true }
): BookEntry? {
    return this.entryClosestTo(
        filter,
        getParameter = { dateTime }
    ) { itemTime -> Duration.between(targetTime, itemTime).seconds }
}

fun Collection<BookEntry>.entryClosestTo(
    targetOdo: Int,
    filter: ((entry: BookEntry) -> Boolean)? = { true }
): BookEntry? {
    return this.entryClosestTo(
        filter,
        getParameter = { odometer }
    ) { itemOdo -> (itemOdo - targetOdo).toLong() }
}

private fun <T> Collection<BookEntry>.entryClosestTo(
    filter: ((entry: BookEntry) -> Boolean)?,
    getParameter: BookEntry.() -> T?,
    distanceFunction: (item: T) -> Long
): BookEntry? {
    val entriesBackwards = sort().reversed().filter(filter ?: { true })

    var previousEntry: BookEntry? = entriesBackwards.firstOrNull { it.getParameter() != null }
    var previousDistance = previousEntry?.let { distanceFunction(it.getParameter()!!) }

    if (previousDistance != null) {
        entriesBackwards.forEach {
            it.getParameter()?.run {
                val diff = distanceFunction(this)
                if (diff < 0) {
                    return if (abs(diff) < abs(previousDistance!!)) it else previousEntry
                }
                previousDistance = diff
                previousEntry = it
            }
        }
    }

    return previousEntry
}

internal fun SizedIterable<BookEntry>.since(date: LocalDate): List<BookEntry> {
    return firstIndexAfter(date.atStartOfDay())
        ?.let { filterIndexed { index, _ -> index >= it } } ?: emptyList()
}

internal fun SizedIterable<BookEntry>.since(odo: Int): List<BookEntry> {
    return firstIndexAfter(odo)
        ?.let { filterIndexed { index, _ -> index >= it } } ?: emptyList()
}

internal fun SizedIterable<BookEntry>.between(from: LocalDate, to: LocalDate): List<BookEntry> {
    val firstEntryIncluded = firstIndexAfter(from.atStartOfDay())
    val firstEntryNotIncluded = firstIndexAfter(to.atStartOfDay())

    return if (firstEntryIncluded == null) {
        emptyList()
    } else if (firstEntryNotIncluded == null) {
        filterIndexed { index, _ -> index >= firstEntryIncluded }
    } else {
        filterIndexed { index, _ -> index >= firstEntryIncluded && index < firstEntryNotIncluded }
    }
}

private fun SizedIterable<BookEntry>.firstIndexAfter(date: LocalDateTime): Int? {
    return sorted().indexOfFirst { it.dateTime?.run { this > date } == true }
        .takeIf { it >= 0 }
}

private fun SizedIterable<BookEntry>.firstIndexAfter(odo: Int): Int? {
    return sorted().indexOfFirst { it.odometer?.run { this > odo } == true }
        .takeIf { it >= 0 }
}
