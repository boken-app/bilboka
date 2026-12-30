package bilboka.core.book

import bilboka.core.book.domain.*
import bilboka.core.report.ReportGenerator
import bilboka.core.trips.domain.Trip
import bilboka.core.user.domain.User
import bilboka.core.vehicle.domain.FuelType
import bilboka.core.vehicle.domain.Vehicle
import org.jetbrains.exposed.v1.core.eq
import org.jetbrains.exposed.v1.jdbc.transactions.transaction
import org.springframework.stereotype.Component
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.Year

@Component
class Book(
    private val reportGenerator: ReportGenerator
) {
    companion object {
        private const val REASONABLE_ODOMETER_INCREASE = 5000
    }

    /** Legger til tanking etter siste tanking, med strengere sjekk av kilometerstand og tidspunkt. */
    fun appendFuel(
        vehicle: Vehicle,
        dateTime: LocalDateTime? = LocalDateTime.now(),
        odoReading: Int?,
        amount: Double?,
        costNOK: Double?,
        enteredBy: User? = null,
        source: String,
        isFull: Boolean = false
    ): BookEntry {
        return transaction {
            val lastFuelEntry = vehicle.lastEntry(EntryType.FUEL) { it.odometer != null }
            lastFuelEntry?.run {
                if (odoReading != null && odoReading < odometer!!) {
                    throw OdometerShouldNotBeDecreasingException("Kilometerstand er lavere enn forrige", odometer!!)
                }
                if (dateTime != null && this.dateTime != null && dateTime < this.dateTime) {
                    throw TimeShouldNotGoBackwardsException("Tidspunkt er lavere enn forrige", this.dateTime!!)
                }
                if (odoReading != null && odoReading > odometer!!.plus(REASONABLE_ODOMETER_INCREASE)) {
                    throw OdometerWayTooLargeException("Unaturlig stor økning i kilometerstand. Er den feil?", odometer!!)
                }
            }

            addFuel(
                vehicle = vehicle,
                enteredBy = enteredBy,
                dateTime = dateTime,
                odoReading = odoReading,
                amount = amount,
                costNOK = costNOK,
                isFull = isFull,
                source = source
            )
        }
    }

    fun addFuel(
        vehicle: Vehicle,
        dateTime: LocalDateTime? = LocalDateTime.now(),
        odoReading: Int?,
        amount: Double?,
        costNOK: Double?,
        enteredBy: User? = null,
        source: String,
        isFull: Boolean = false
    ): BookEntry {
        return transaction {
            val entries = vehicle.bookEntries.toList()
            entries.checkFuelDuplicate(odoReading, amount, costNOK)
            if (isFull) {
                entries.checkFullTankDuplicate(odoReading)
            }
            validateFuelValues(amount, costNOK)
            newEntry(vehicle, EntryType.FUEL, dateTime, odoReading, enteredBy, source) {
                this.amount = amount
                this.costNOK = costNOK
                this.isFullTank = isFull
            }
        }
    }

    fun addMaintenance(
        vehicle: Vehicle,
        maintenanceItem: String,
        odoReading: Int?,
        amount: Double? = null,
        costNOK: Double? = null,
        comment: String? = null,
        enteredBy: User? = null,
        source: String,
        dateTime: LocalDateTime? = LocalDateTime.now(),
        createIfMissing: Boolean = false
    ): BookEntry {
        return transaction {
            val itemEntity = MaintenanceItems.getItem(maintenanceItem)
                ?: if (createIfMissing) MaintenanceItem.new { item = maintenanceItem }
                else throw MaintenanceItemMissingException(maintenanceItem)
            vehicle.bookEntries.toList().checkMaintenanceDuplicate(itemEntity, odoReading)
            newEntry(vehicle, EntryType.MAINTENANCE, dateTime, odoReading, enteredBy, source) {
                this.maintenanceItem = itemEntity
                this.comment = comment
                this.amount = amount
                this.costNOK = costNOK
            }
        }
    }

    fun addComment(
        vehicle: Vehicle,
        comment: String,
        odoReading: Int? = null,
        costNOK: Double? = null,
        enteredBy: User? = null,
        source: String,
        dateTime: LocalDateTime? = LocalDateTime.now(),
    ): BookEntry {
        return transaction {
            newEntry(vehicle, EntryType.BASIC, dateTime, odoReading, enteredBy, source) {
                this.comment = comment
                this.costNOK = costNOK
            }
        }
    }

    private fun newEntry(
        forVehicle: Vehicle,
        entryType: EntryType,
        at: LocalDateTime?,
        odoReading: Int?,
        by: User?,
        from: String,
        init: BookEntry.() -> Unit = {}
    ): BookEntry {
        forVehicle.bookEntries.toList().validateNewEntry(at, odoReading)
        return BookEntry.new {
            vehicle = forVehicle
            type = entryType
            dateTime = at
            odometer = odoReading
            enteredBy = by
            source = from
            init()
        }
    }

    /** Markerer en tanking som full tank. Den må ha kilometerstand, så estimatene kan regne fra den. */
    fun setIsFullTank(entryId: Int): BookEntry? {
        return transaction {
            BookEntry.findById(entryId)
                ?.takeIf { it.type == EntryType.FUEL }
                ?.apply {
                    val odo = odometer ?: throw BookEntryException("Full tank må ha kilometerstand.")
                    vehicle.bookEntries.toList().filter { it != this }.checkFullTankDuplicate(odo)
                    isFullTank = true
                }
        }
    }

    fun getLastFuelPrices(n: Int = 5, fuelType: FuelType? = null): List<Pair<LocalDate, Double>> {
        return transaction {
            BookEntry
                .find { BookEntries.type eq EntryType.FUEL }
                .asSequence()
                .filter { it.dateTime != null }
                .sortedDescending()
                .filter { it.pricePerLiter() != null }
                .filter { fuelType?.run { it.vehicle.fuelType == this } ?: true }
                .take(n)
                .map { Pair(it.dateTime!!.toLocalDate(), it.pricePerLiter() as Double) }
                .toList()
        }
    }

    fun noteTripStart(trip: Trip): BookEntry {
        return transaction {
            newEntry(trip.vehicle, EntryType.EVENT, trip.dateTimeStart, trip.odometerStart, trip.enteredBy, "INTERNAL") {
                event = EventType.TRIP_START
                comment = "Startet tur '${trip.tripName}'"
            }
        }
    }

    fun noteTripEnd(trip: Trip, endedBy: User?): BookEntry {
        return transaction {
            val endTime = trip.dateTimeEnd ?: throw BookEntryException("Mangler avslutningstidspunkt for tur")
            val endOdo = trip.odometerEnd ?: throw BookEntryException("Mangler avslutnings-kilometer for tur")
            newEntry(trip.vehicle, EntryType.EVENT, endTime, endOdo, endedBy, "INTERNAL") {
                event = EventType.TRIP_END
                comment = "Avsluttet tur '${trip.tripName}'"
            }
        }
    }

    fun addPKK(
        vehicle: Vehicle,
        dateTime: LocalDateTime?,
        odoReading: Int?,
        enteredBy: User?,
        source: String
    ): BookEntry {
        return transaction {
            requireTimeOrOdo(dateTime, odoReading)
            newEntry(vehicle, EntryType.EVENT, dateTime, odoReading, enteredBy, source) {
                event = EventType.EU_KONTROLL_OK
            }
        }
    }

    fun addService(
        vehicle: Vehicle,
        dateTime: LocalDateTime?,
        odoReading: Int?,
        enteredBy: User?,
        source: String
    ): BookEntry {
        return transaction {
            requireTimeOrOdo(dateTime, odoReading)
            newEntry(vehicle, EntryType.EVENT, dateTime, odoReading, enteredBy, source) {
                event = EventType.SERVICE
            }
        }
    }

    private fun requireTimeOrOdo(dateTime: LocalDateTime?, odoReading: Int?) {
        check(dateTime != null || odoReading != null)
    }

    fun deleteEntry(id: Int) {
        transaction {
            BookEntry.findById(id)?.delete()
        }
    }

    fun maintenanceItems(): Set<String> {
        return transaction {
            MaintenanceItem.all().map { it.item }
        }.toSet()
    }

    fun addMaintenanceItem(newItem: String) {
        transaction {
            MaintenanceItem.new { item = newItem }
        }
    }

    fun getMaintenanceReport(vehicle: Vehicle): ByteArray? {
        return transaction {
            reportIfNotEmpty(
                header = "Vedlikeholdsrapport for ${vehicle.displayName()}",
                entries = vehicle.bookEntries.filter { it.type != EntryType.FUEL }
            )
        }
    }

    fun getReport(vehicle: Vehicle, year: Int? = null): ByteArray? {
        return transaction {
            if (year != null) reportOfYear(vehicle, Year.of(year)) else reportOfLastEntries(vehicle)
        }
    }

    private fun reportOfYear(vehicle: Vehicle, year: Year): ByteArray? {
        return reportIfNotEmpty(
            header = "Rapport for $year, ${vehicle.displayName()}",
            entries = vehicle.bookEntries.between(year.atDay(1), year.plusYears(1).atDay(1))
        )
    }

    private fun reportOfLastEntries(vehicle: Vehicle): ByteArray? {
        val lastYear = vehicle.bookEntries.since(LocalDate.now().minusYears(1))
        val last10k = vehicle.lastOdometer()?.minus(10000)?.let { vehicle.bookEntries.since(it) } ?: listOf()
        return if (lastYear.size > last10k.size)
            reportIfNotEmpty(
                header = "Rapport for siste år, ${vehicle.displayName()}",
                entries = lastYear
            ) else reportIfNotEmpty(
            header = "Rapport for siste 10 000 km, ${vehicle.displayName()}",
            entries = last10k
        )
    }

    private fun reportIfNotEmpty(header: String, entries: List<BookEntry>): ByteArray? {
        return entries.filterNot { it.isTripEvent() }.takeIf { it.isNotEmpty() }?.let {
            reportGenerator.generateReport(
                header = header,
                entries = it
            )
        }
    }
}

private fun BookEntry.isTripEvent() = event == EventType.TRIP_START || event == EventType.TRIP_END

class OdometerShouldNotBeDecreasingException(message: String, val lastOdometer: Int) : BookEntryException(message)
class OdometerWayTooLargeException(message: String, val lastOdometer: Int) : BookEntryException(message)
class TimeShouldNotGoBackwardsException(message: String, val lastTime: LocalDateTime) : BookEntryException(message)
