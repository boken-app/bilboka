package bilboka.core

import bilboka.core.book.domain.*
import bilboka.core.vehicle.domain.Vehicle
import org.jetbrains.exposed.v1.jdbc.transactions.transaction
import java.time.LocalDateTime

/** Lagrer en oppføring direkte, uten validering, for å sette opp testdata. */
fun Vehicle.addTestEntry(
    type: EntryType = EntryType.FUEL,
    odometer: Int? = null,
    dateTime: LocalDateTime? = LocalDateTime.now(),
    amount: Double? = null,
    costNOK: Double? = null,
    isFull: Boolean? = null,
    maintenanceItem: String? = null,
    event: EventType? = null,
    comment: String? = null,
): BookEntry {
    val testVehicle = this
    return transaction {
        val itemEntity = maintenanceItem?.let {
            MaintenanceItems.getItem(it) ?: MaintenanceItem.new { item = it }
        }
        BookEntry.new {
            this.vehicle = testVehicle
            this.type = type
            this.odometer = odometer
            this.dateTime = dateTime
            this.amount = amount
            this.costNOK = costNOK
            this.isFullTank = isFull
            this.maintenanceItem = itemEntity
            this.event = event
            this.comment = comment
            this.source = "test"
        }
    }
}
