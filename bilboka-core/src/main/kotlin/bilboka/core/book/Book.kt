package bilboka.core.book

import bilboka.core.book.domain.*
import bilboka.core.report.ReportGenerator
import bilboka.core.trips.domain.Trip
import bilboka.core.user.domain.User
import bilboka.core.vehicle.VehicleService
import bilboka.core.vehicle.domain.FuelType
import bilboka.core.vehicle.domain.Vehicle
import org.jetbrains.exposed.v1.core.eq
import org.jetbrains.exposed.v1.jdbc.SizedIterable
import org.jetbrains.exposed.v1.jdbc.transactions.transaction
import org.springframework.stereotype.Component
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.Year
import kotlin.math.sign

@Component
class Book(
    private val vehicleService: VehicleService,
    private val reportGenerator: ReportGenerator
) {
    companion object {
        private const val REASONABLE_ODOMETER_INCREASE = 5000
    }

    fun appendFuelEntry(
        vehicleName: String,
        dateTime: LocalDateTime? = LocalDateTime.now(),
        odoReading: Int?,
        amount: Double?,
        costNOK: Double?,
        enteredBy: User? = null,
        source: String,
        isFull: Boolean = false
    ): BookEntry {
        return transaction {
            val vehicle = vehicleService.getVehicle(vehicleName)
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

            addFuelForVehicle(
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

    fun addFuelForVehicle(
        vehicleName: String,
        dateTime: LocalDateTime? = LocalDateTime.now(),
        odoReading: Int?,
        amount: Double?,
        costNOK: Double?,
        enteredBy: User? = null,
        source: String,
        isFull: Boolean = false
    ): BookEntry {
        return transaction {
            val vehicle = vehicleService.getVehicle(vehicleName)
            addFuelForVehicle(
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

    fun addFuelForVehicle(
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
            validateFuelEntry(vehicle, dateTime, odoReading, amount, costNOK)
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

    private fun validateFuelEntry( // TODO mye av dette bør være generisk validering på alle entries
        vehicle: Vehicle,
        dateTime: LocalDateTime?,
        odoReading: Int?,
        amount: Double?,
        costNOK: Double?
    ) {
        vehicle.lastEntry(EntryType.FUEL)?.checkIfDuplicate(odoReading, amount, costNOK)
        odoReading?.validateAsOdometer()
        amount?.validateAsAmount()
        costNOK?.validateAsCost()
        amount?.let { costNOK?.div(it) }?.validateAsPricePerLiter()
        vehicle.lastEntry()?.checkChronologyAgainst(dateTime, odoReading)
    }

    fun setIsFullTank(vehicleName: String, odoReading: Int): BookEntry? {
        return transaction {
            vehicleService.getVehicle(vehicleName).bookEntries
                .find { it.odometer == odoReading && it.type == EntryType.FUEL }
                ?.apply { isFullTank = true }
        }
    }

    fun getLastFuelEntry(vehicle: String): BookEntry? {
        return transaction {
            vehicleService.getVehicle(vehicle).lastEntry(EntryType.FUEL)
        }
    }

    fun getLastFuelPrices(n: Int = 5, fuelType: FuelType? = null): List<Pair<LocalDate, Double>> {
        return transaction {
            BookEntry
                .find { BookEntries.type eq EntryType.FUEL }
                .asSequence()
                .sortedByDescending { it.dateTime }
                .filter { it.dateTime != null }
                .filter { it.pricePerLiter() != null }
                .filter { fuelType?.run { it.vehicle.fuelType == this } ?: true }
                .take(n)
                .map { Pair(it.dateTime!!.toLocalDate(), it.pricePerLiter() as Double) }
                .toList()
        }
    }

    fun noteTripStart(trip: Trip): BookEntry {
        return transaction {
            trip.vehicle.bookEntries.validateChronologyOf(trip.dateTimeStart, trip.odometerStart)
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
            trip.vehicle.bookEntries.validateChronologyOf(endTime, endOdo)
            newEntry(trip.vehicle, EntryType.EVENT, endTime, endOdo, endedBy, "INTERNAL") {
                event = EventType.TRIP_END
                comment = "Avsluttet tur '${trip.tripName}'"
            }
        }
    }

    fun refreshPKK(vehicle: Vehicle, odometer: Int?, enteredBy: User?, source: String): BookEntry? {
        val lastPKK = transaction { vehicle.lastPKK()?.dateTime?.toLocalDate() }

        vehicleService.getAutosysKjoretoydata(vehicle).periodiskKjoretoyKontroll?.run {
            if (lastPKK == null || lastPKK.plusMonths(1).isBefore(sistGodkjent)) {
                return addPKK(vehicle, sistGodkjent?.atStartOfDay(), odometer, enteredBy, "$source|autosys")
            }
        }
        return null
    }

    fun addPKK(
        vehicle: Vehicle,
        dateTime: LocalDateTime?,
        odoReading: Int?,
        enteredBy: User?,
        source: String
    ): BookEntry {
        return transaction {
            validateTimeAndOrOdo(vehicle.bookEntries, dateTime, odoReading)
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
            validateTimeAndOrOdo(vehicle.bookEntries, dateTime, odoReading)
            newEntry(vehicle, EntryType.EVENT, dateTime, odoReading, enteredBy, source) {
                event = EventType.SERVICE
            }
        }
    }

    private fun validateTimeAndOrOdo(entries: SizedIterable<BookEntry>, dateTime: LocalDateTime?, odoReading: Int?) {
        check(dateTime != null || odoReading != null)
        if (dateTime != null && odoReading != null) {
            entries.validateChronologyOf(dateTime, odoReading)
        }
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
                header = "Vedlikeholdsrapport for ${vehicle.name}${vehicle.tegnkombinasjonVisning?.let { " ($it)" } ?: ""}",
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
            header = "Rapport for $year, ${vehicle.name}${vehicle.tegnkombinasjonVisning?.let { " ($it)" } ?: ""}",
            entries = vehicle.bookEntries.between(year.atDay(1), year.plusYears(1).atDay(1))
        )
    }

    private fun reportOfLastEntries(vehicle: Vehicle): ByteArray? {
        val lastYear = vehicle.bookEntries.since(LocalDate.now().minusYears(1))
        val last10k = vehicle.lastOdometer()?.minus(10000)?.let { vehicle.bookEntries.since(it) } ?: listOf()
        return if (lastYear.size > last10k.size)
            reportIfNotEmpty(
                header = "Rapport for siste år, ${vehicle.name}${vehicle.tegnkombinasjonVisning?.let { " ($it)" } ?: ""}",
                entries = lastYear
            ) else reportIfNotEmpty(
            header = "Rapport for siste 10 000 km, ${vehicle.name}${vehicle.tegnkombinasjonVisning?.let { " ($it)" } ?: ""}",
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

private fun BookEntry.checkIfDuplicate(odoReading: Int?, amount: Double?, costNOK: Double?) {
    if (this.odometer == odoReading
        && this.amount == amount
        && this.costNOK == costNOK
    ) {
        throw DuplicateBookEntryException()
    }
}

fun Double.validateAsAmount() {
    if (this > 1000) {
        throw BookEntryException("Usannsynlig verdi for mengde.")
    }
}

fun Double.validateAsCost() {
    if (this > 10000) {
        throw BookEntryException("Usannsynlig verdi for kostnad.")
    }
}

fun Double.validateAsPricePerLiter() {
    if (this > 100 || this < 1) {
        throw BookEntryException("Usannsynlig verdi for pris.")
    }
}

fun Int.validateAsOdometer() {
    if (this > 10000000) {
        throw BookEntryException("Usannsynlig verdi for kilometerstand.")
    }
}

private fun SizedIterable<BookEntry>.validateChronologyOf(
    dateTime: LocalDateTime,
    odometer: Int
) {
    toList().entryClosestTo(dateTime)
        ?.checkChronologyAgainst(dateTime, odometer)
}

private fun BookEntry.checkChronologyAgainst(dateTime: LocalDateTime?, odoReading: Int?) {
    if (odoReading == null || this.odometer == null) {
        return
    }
    val odoComparison = this.odometer?.compareTo(odoReading)
    val dateComparison = this.dateTime?.compareTo(dateTime ?: LocalDateTime.now())
    if (odoComparison != 0 && dateComparison?.sign != odoComparison?.sign) {
        throw BookEntryChronologyException("Angitt kilometerstand er ikke i kronologisk rekkefølge med tidligere angitt.")
    }
}

fun String.toMaintenanceItem(): String {
    return this.normalizeAsMaintenanceItem()
}

private fun SizedIterable<BookEntry>.since(date: LocalDate): List<BookEntry> {
    return firstIndexAfter(date.atStartOfDay())
        ?.let { filterIndexed { index, _ -> index >= it } } ?: emptyList()
}

private fun SizedIterable<BookEntry>.since(odo: Int): List<BookEntry> {
    return firstIndexAfter(odo)
        ?.let { filterIndexed { index, _ -> index >= it } } ?: emptyList()
}

private fun SizedIterable<BookEntry>.between(from: LocalDate, to: LocalDate): List<BookEntry> {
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

class OdometerShouldNotBeDecreasingException(message: String, val lastOdometer: Int) : BookEntryException(message)
class OdometerWayTooLargeException(message: String, val lastOdometer: Int) : BookEntryException(message)
class TimeShouldNotGoBackwardsException(message: String, val lastTime: LocalDateTime) : BookEntryException(message)
