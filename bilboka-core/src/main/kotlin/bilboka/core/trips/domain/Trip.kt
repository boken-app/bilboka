package bilboka.core.trips.domain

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
import org.jetbrains.exposed.v1.jdbc.transactions.transaction
import java.time.Instant
import java.time.LocalDateTime

object Trips : IntIdTable() {
    val dateTimeStart = datetime("datetime_start")
    val dateTimeEnd = datetime("datetime_end").nullable()
    val tripName = varchar("trip_name", 255)
    val vehicle = reference("vehicle", Vehicles)
    val odometerStart = integer("odometer_start")
    val odometerEnd = integer("odometer_end").nullable()
    val comment = varchar("comment", 255).nullable()
    val enteredBy = reference("entered_by", Users).nullable()
    val creationTimestamp = timestamp("created_timestamp").clientDefault { Instant.now() }
}

class Trip(id: EntityID<Int>) : IntEntity(id) {
    companion object : IntEntityClass<Trip>(Trips)

    var dateTimeStart by Trips.dateTimeStart
    var dateTimeEnd by Trips.dateTimeEnd
    var tripName by Trips.tripName
    var vehicle by Vehicle referencedOn Trips.vehicle
    var odometerStart by Trips.odometerStart
    var odometerEnd by Trips.odometerEnd
    var comment by Trips.comment
    var enteredBy by User optionalReferencedOn Trips.enteredBy
    var creationTimestamp by Trips.creationTimestamp

    fun end(odo: Int, dateTime: LocalDateTime = LocalDateTime.now()) {
        transaction {
            dateTimeEnd = dateTime
            odometerEnd = odo
        }
    }

    fun distanceInKilometers(): Int? {
        return odometerEnd?.minus(odometerStart)
            ?.let { vehicle.odometerUnit?.convertToKilometers(it) ?: it }
    }

    fun isActive(): Boolean {
        return dateTimeEnd == null
    }
}
