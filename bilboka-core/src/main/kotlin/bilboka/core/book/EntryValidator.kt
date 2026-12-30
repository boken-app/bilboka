package bilboka.core.book

import bilboka.core.book.domain.BookEntry
import bilboka.core.book.domain.EntryType
import bilboka.core.book.domain.MaintenanceItem
import java.time.LocalDateTime

/**
 * Validering som er felles for alle oppføringer: kilometerstanden må være rimelig, og tidspunkt og
 * kilometerstand må passe inn mellom nærmeste oppføring før og etter som har begge deler.
 * En oppføring med bare tidspunkt eller bare kilometerstand sjekkes ikke for kronologi.
 */
internal fun Collection<BookEntry>.validateNewEntry(dateTime: LocalDateTime?, odometer: Int?) {
    odometer?.validateAsOdometer()
    validateChronologyOf(dateTime, odometer)
}

internal fun validateFuelValues(amount: Double?, costNOK: Double?) {
    amount?.validateAsAmount()
    costNOK?.validateAsCost()
    amount?.let { costNOK?.div(it) }?.validateAsPricePerLiter()
}

internal fun Collection<BookEntry>.checkFuelDuplicate(odometer: Int?, amount: Double?, costNOK: Double?) {
    lastDated(EntryType.FUEL)?.run {
        if (this.odometer == odometer && this.amount == amount && this.costNOK == costNOK) {
            throw DuplicateBookEntryException()
        }
    }
}

/** En full tank må ha kilometerstand, og det kan bare være én full tank per kilometerstand. */
internal fun Collection<BookEntry>.validateFullTank(odometer: Int?) {
    if (odometer == null) {
        throw BookEntryException("Full tank må ha kilometerstand.")
    }
    if (any { it.type == EntryType.FUEL && it.isFullTank == true && it.odometer == odometer }) {
        throw DuplicateBookEntryException("Full tank er allerede registrert ved $odometer.")
    }
}

internal fun Collection<BookEntry>.checkMaintenanceDuplicate(item: MaintenanceItem, odometer: Int?) {
    if (odometer != null && any { it.maintenanceItem == item && it.odometer == odometer }) {
        throw DuplicateBookEntryException("${item.item} er allerede registrert ved $odometer.")
    }
}

private fun Collection<BookEntry>.lastDated(type: EntryType): BookEntry? {
    return filter { it.type == type && it.dateTime != null }.maxByOrNull { it.dateTime!! }
}

private fun Collection<BookEntry>.validateChronologyOf(dateTime: LocalDateTime?, odometer: Int?) {
    if (dateTime == null || odometer == null) {
        return
    }
    val complete = filter { it.dateTime != null && it.odometer != null }
    val byTimeAndOdo = compareBy<BookEntry>({ it.dateTime }, { it.odometer })
    val previous = complete.filter { it.dateTime!! <= dateTime }.maxWithOrNull(byTimeAndOdo)
    val next = complete.filter { it.dateTime!! > dateTime }.minWithOrNull(byTimeAndOdo)

    if ((previous != null && previous.odometer!! > odometer) || (next != null && next.odometer!! < odometer)) {
        throw BookEntryChronologyException("Angitt kilometerstand er ikke i kronologisk rekkefølge med tidligere angitt.")
    }
}

private fun Double.validateAsAmount() {
    if (this > 1000) {
        throw BookEntryException("Usannsynlig verdi for mengde.")
    }
}

private fun Double.validateAsCost() {
    if (this > 10000) {
        throw BookEntryException("Usannsynlig verdi for kostnad.")
    }
}

private fun Double.validateAsPricePerLiter() {
    if (this > 100 || this < 1) {
        throw BookEntryException("Usannsynlig verdi for pris.")
    }
}

private fun Int.validateAsOdometer() {
    if (this > 10000000) {
        throw BookEntryException("Usannsynlig verdi for kilometerstand.")
    }
}
