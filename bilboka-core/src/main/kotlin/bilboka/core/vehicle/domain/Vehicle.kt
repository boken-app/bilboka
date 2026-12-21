package bilboka.core.vehicle.domain

import bilboka.core.book.domain.*
import bilboka.core.fuelestimation.*
import org.jetbrains.exposed.v1.core.dao.id.EntityID
import org.jetbrains.exposed.v1.core.dao.id.IntIdTable
import org.jetbrains.exposed.v1.dao.IntEntity
import org.jetbrains.exposed.v1.dao.IntEntityClass
import org.jetbrains.exposed.v1.javatime.timestamp
import java.time.Instant
import java.time.LocalDateTime

object Vehicles : IntIdTable() {
    val name = varchar("name", 50).uniqueIndex()
    val nicknames = text("nicknames").default("")
    val tegnkombinasjonVisning = varchar("tegnkombinasjon_visning", 15).nullable()
    val odometerUnit = enumerationByName("odo_unit", 20, OdometerUnit::class).nullable()
    val fuelType = enumerationByName("fuel_type", 15, FuelType::class).nullable()
    val tankVolume = integer("tank_volume").nullable()
    val creationTimestamp = timestamp("created_timestamp").clientDefault { Instant.now() }
}

class Vehicle(id: EntityID<Int>) : IntEntity(id) {
    companion object : IntEntityClass<Vehicle>(Vehicles, Vehicle::class.java) {
        const val SEPARATOR = "|"
    }

    var name by Vehicles.name
    var nicknames by Vehicles.nicknames.transform(
        { a -> a.joinToString(SEPARATOR) },
        { str -> str.split(SEPARATOR).toSet() }
    )
    var tegnkombinasjonVisning by Vehicles.tegnkombinasjonVisning
    var odometerUnit by Vehicles.odometerUnit
    var fuelType by Vehicles.fuelType
    var tankVolume by Vehicles.tankVolume
    val bookEntries by BookEntry referrersOn BookEntries.vehicle
    val creationTimestamp by Vehicles.creationTimestamp

    /** Navnet, med registreringsnummer i parentes hvis det er kjent. */
    fun displayName(): String {
        return name + (tegnkombinasjonVisning?.let { " ($it)" } ?: "")
    }

    fun tegnkombinasjonNormalisert(): String? {
        return tegnkombinasjonVisning?.normaliserTegnkombinasjon()
    }

    fun lastEntry(): BookEntry? {
        return datedEntries()
            .maxWithOrNull(byTimeThenOdometer)
    }

    fun lastOdometer(): Int? {
        return lastOdometerEntry()?.odometer
    }

    fun lastOdometerEntry(): BookEntry? {
        return datedEntries()
            .filter { it.odometer != null }
            .maxWithOrNull(byTimeThenOdometer)
    }

    fun lastPKK(): BookEntry? {
        return lastEvent(EventType.EU_KONTROLL_OK)
    }

    fun lastEvent(eventType: EventType): BookEntry? {
        return lastEntry(EntryType.EVENT) { it.event == eventType }
    }

    fun lastEntry(type: EntryType, extraFilter: ((BookEntry) -> Boolean)? = null): BookEntry? {
        return datedEntries()
            .filter { it.type == type }
            .run { extraFilter?.let { filter(it) } ?: this }
            .maxWithOrNull(byTimeThenOdometer)
    }

    fun lastMaintenance(maintenanceItem: String): BookEntry? {
        val maintenanceOfRightType = bookEntries
            .filter { it.type == EntryType.MAINTENANCE }
            .filter { it.maintenanceItem == MaintenanceItems.getItem(maintenanceItem) }

        val lastWithDate = maintenanceOfRightType.filter { it.dateTime != null }.maxWithOrNull(byTimeThenOdometer)
        val lastWithOdo = maintenanceOfRightType.filter { it.odometer != null }.maxByOrNull { it.odometer!! }
        return lastWithDate?.let {
            if (it.odometer != null && it.odometer!! < (lastWithOdo?.odometer ?: 0)) lastWithOdo else it
        } ?: lastWithOdo
    }

    fun lastConsumptionEstimate(): ConsumptionPointEstimationResult? {
        return ConsumptionEstimator(bookEntries.toList()).lastEstimate(odometerUnit)
    }

    fun consumptionLastKm(kilometers: Int): ConsumptionPointEstimationResult? {
        return lastOdometer()
            ?.let { odometerUnit?.convertToKilometers(it) }
            ?.let { lastKilometer ->
                ConsumptionEstimator(bookEntries.toList()).closestSpotEstimateBetween(
                    lastKilometer.minus(kilometers).let { odometerUnit!!.convertFromKilometers(it) },
                    lastKilometer.let { odometerUnit!!.convertFromKilometers(it) },
                    odometerUnit
                )
            }
    }

    fun consumptionBetween(odoStart: Int, odoEnd: Int): ContinousEstimationResult? {
        return ConsumptionEstimator(bookEntries.toList()).continousEstimateBetween(
            firstOdo = odoStart,
            lastOdo = odoEnd,
            odoUnit = odometerUnit
        )
    }

    fun consumptionSince(time: LocalDateTime): ConsumptionPointEstimationResult? {
        return lastEntry()?.dateTime?.let {
            ConsumptionEstimator(bookEntries.toList()).closestSpotEstimateBetween(time, it, odometerUnit)
        }
    }

    fun tankEstimate(currentOdo: Int): TankEstimateResult? {
        return tankVolume?.run { TankEstimator.estimate(bookEntries.toList(), this.toDouble(), currentOdo) }
    }

    private fun datedEntries(): List<BookEntry> {
        return bookEntries.filter { it.dateTime != null }
    }

    fun fuelType(): FuelType {
        return fuelType ?: throw IllegalStateException("Kjøretøy mangler fueltype")
    }

    fun isCalled(calledName: String): Boolean {
        return calledName.normalizeName() == name.normalizeName()
                || nicknames.map { it.normalizeName() }.contains(calledName.normalizeName())
                || hasTegnkombinasjon(calledName)
    }

    fun hasTegnkombinasjon(tegnkombinasjon: String): Boolean {
        return tegnkombinasjon.normaliserTegnkombinasjon() == tegnkombinasjonNormalisert()
    }
}

/** Ved likt tidspunkt regnes oppføringen med høyest kilometerstand som den siste. */
private val byTimeThenOdometer = compareBy<BookEntry>({ it.dateTime }, { it.odometer })

fun String.normaliserTegnkombinasjon(): String {
    return this.uppercase().replace(" ", "").replace("-", "")
}

fun String.normalizeName(): String {
    return this.lowercase().replace(" ", "")
}
