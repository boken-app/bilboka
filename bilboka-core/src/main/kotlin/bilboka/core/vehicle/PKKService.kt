package bilboka.core.vehicle

import bilboka.core.book.Book
import bilboka.core.book.domain.BookEntry
import bilboka.core.user.domain.User
import bilboka.core.vehicle.domain.Vehicle
import org.jetbrains.exposed.v1.jdbc.transactions.transaction
import org.springframework.stereotype.Service

@Service
class PKKService(
    private val vehicleService: VehicleService,
    private val book: Book
) {

    /**
     * Henter siste godkjente EU-kontroll fra Autosys, og fører den inn i boka hvis den er nyere enn den
     * som allerede er registrert. Returnerer den nye oppføringen, eller null hvis det ikke var noe å oppdatere.
     */
    fun refreshPKK(vehicle: Vehicle, odometer: Int?, enteredBy: User?, source: String): BookEntry? {
        val sistGodkjent = vehicleService.getAutosysKjoretoydata(vehicle)
            .periodiskKjoretoyKontroll?.sistGodkjent
            ?: return null

        return transaction {
            val lastPKK = vehicle.lastPKK()?.dateTime?.toLocalDate()
            if (lastPKK == null || lastPKK.plusMonths(1).isBefore(sistGodkjent)) {
                book.addPKK(vehicle, sistGodkjent.atStartOfDay(), odometer, enteredBy, "$source|autosys")
            } else {
                null
            }
        }
    }
}
