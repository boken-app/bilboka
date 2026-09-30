package bilboka.core.book.domain

import bilboka.core.user.domain.User
import bilboka.core.user.domain.Users
import bilboka.core.vehicle.domain.Vehicle
import bilboka.core.vehicle.domain.Vehicles
import org.jetbrains.exposed.v1.core.dao.id.EntityID
import org.jetbrains.exposed.v1.core.dao.id.IntIdTable
import org.jetbrains.exposed.v1.dao.IntEntity
import org.jetbrains.exposed.v1.dao.IntEntityClass
import org.jetbrains.exposed.v1.javatime.datetime
import org.jetbrains.exposed.v1.javatime.timestamp
import java.time.Instant.now

object BookEntries : IntIdTable() {
    val dateTime = datetime("datetime").nullable()
    val vehicle = reference("vehicle", Vehicles)
    val odometer = integer("odometer").nullable()
    val type = enumerationByName("type", 50, EntryType::class)
    val amount = double("amount").nullable()
    val costNOK = double("cost_nok").nullable()
    val isFullTank = bool("is_full").nullable()
    val maintenanceItem = reference("maintenance_item", MaintenanceItems).nullable()
    val event = enumerationByName("event", 50, EventType::class).nullable()
    val comment = varchar("comment", 255).nullable()
    val enteredBy = reference("entered_by", Users).nullable()
    val dataSource = varchar("source", 50)
    val creationTimestamp = timestamp("created_timestamp").clientDefault { now() }
}

class BookEntry(id: EntityID<Int>) : IntEntity(id), Comparable<BookEntry> {
    companion object : IntEntityClass<BookEntry>(BookEntries)

    var dateTime by BookEntries.dateTime
    var vehicle by Vehicle referencedOn BookEntries.vehicle
    var odometer by BookEntries.odometer
    var type by BookEntries.type
    var amount by BookEntries.amount
    var costNOK by BookEntries.costNOK
    var isFullTank by BookEntries.isFullTank
    var maintenanceItem by MaintenanceItem optionalReferencedOn BookEntries.maintenanceItem
    var event by BookEntries.event
    var comment by BookEntries.comment
    var enteredBy by User optionalReferencedOn BookEntries.enteredBy
    var source by BookEntries.dataSource
    var creationTimestamp by BookEntries.creationTimestamp

    fun pricePerLiter(): Double? {
        if (costNOK == null || amount == null) {
            return null
        }
        return (costNOK!! / amount!!)
    }

    override fun compareTo(other: BookEntry): Int {
        return when {
            (dateTime != null && other.dateTime != null) -> compareBy<BookEntry> { it.dateTime }
                .thenComparing(compareBy { it.odometer })
                .compare(this, other)

            (odometer != null && other.odometer != null) -> compareValues(odometer, other.odometer)
            else -> nullsFirst(compareBy<BookEntry> { it.dateTime })
                .thenComparing(nullsLast(compareBy { odometer }))
                .thenComparing(compareBy { creationTimestamp })
                .thenComparing(nullsLast(compareBy { type }))
                .thenComparing(nullsLast(compareBy { maintenanceItem?.item }))
                .thenComparing(nullsLast(compareBy { event }))
                .thenComparing(nullsLast(compareBy { amount }))
                .thenComparing(nullsLast(compareBy { costNOK }))
                .thenComparing(nullsLast(compareBy { source }))
                .compare(this, other)
        }
    }
}

fun Collection<BookEntry>.sort(): List<BookEntry> {
    return sortedBy { it.dateTime }.sortedBy { it.odometer }.sorted()
}
