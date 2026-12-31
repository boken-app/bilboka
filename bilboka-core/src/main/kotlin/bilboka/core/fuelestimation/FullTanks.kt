package bilboka.core.fuelestimation

import bilboka.core.book.domain.BookEntry

/**
 * Fulle tanker estimatene kan regne fra, gitt sorterte oppføringer. De må ha kilometerstand, og bare den siste
 * fulle tanken ved en kilometerstand teller. Tidligere fulle tanker ved samme kilometerstand kan ikke ha vært
 * helt fulle, så de regnes som delvise fyllinger.
 */
internal fun List<BookEntry>.fullTanks(): Set<BookEntry> {
    return filter { it.isFullTank == true && it.odometer != null }
        .associateBy { it.odometer }
        .values
        .toSet()
}
