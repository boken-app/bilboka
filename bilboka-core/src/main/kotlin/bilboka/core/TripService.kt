package bilboka.core

import bilboka.core.book.Book
import bilboka.core.fuelestimation.ConsumptionEstimator
import bilboka.core.report.ReportGenerator
import bilboka.core.trips.TripSummary
import bilboka.core.trips.domain.Trip
import bilboka.core.trips.domain.Trips
import bilboka.core.trips.summarize
import bilboka.core.user.domain.User
import bilboka.core.vehicle.domain.Vehicle
import org.jetbrains.exposed.v1.core.eq
import org.jetbrains.exposed.v1.jdbc.transactions.transaction
import org.springframework.stereotype.Service
import java.time.LocalDateTime

@Service
class TripService(
    val carBook: Book,
    private val reportGenerator: ReportGenerator
) {

    fun startTrip(
        vehicle: Vehicle,
        tripName: String,
        odo: Int,
        startedBy: User? = null,
        dateTime: LocalDateTime = LocalDateTime.now()
    ): Trip {
        return transaction {
            Trip.new {
                this.vehicle = vehicle
                this.odometerStart = odo
                this.tripName = tripName
                this.dateTimeStart = dateTime
                this.enteredBy = startedBy
            }.also { carBook.noteTripStart(it) }
        }
    }

    fun endCurrentTrip(
        vehicle: Vehicle,
        odo: Int,
        endedBy: User? = null,
        dateTime: LocalDateTime = LocalDateTime.now()
    ): Trip? {
        return transaction {
            getActiveTrip(vehicle)
                ?.apply { end(odo, dateTime) }
                ?.also { carBook.noteTripEnd(it, endedBy) }
        }
    }

    fun getActiveTrip(vehicle: Vehicle): Trip? {
        return transaction {
            Trip.all().filter { it.vehicle.id == vehicle.id && it.isActive() }
                .apply { if (size > 1) throw MultipleTripsException() }
                .singleOrNull()
        }
    }

    fun getSummary(trip: Trip): TripSummary {
        return transaction {
            trip.summarize(ConsumptionEstimator(trip.vehicle.bookEntries.toList()))
        }
    }

    /** Alle turer for bilen, eller bare de som startet i [year] hvis det er angitt. */
    fun getTripReport(vehicle: Vehicle, year: Int? = null): ByteArray? {
        return transaction {
            Trip.find { Trips.vehicle eq vehicle.id }
                .filter { year == null || it.dateTimeStart.year == year }
                .takeIf { it.isNotEmpty() }
                ?.let { trips ->
                    val estimator = ConsumptionEstimator(vehicle.bookEntries.toList())
                    reportGenerator.generateTripReport(
                        header = "Turrapport for ${year?.let { "$year, " } ?: ""}${vehicle.name}" +
                                (vehicle.tegnkombinasjonVisning?.let { " ($it)" } ?: ""),
                        trips = trips.map { it.summarize(estimator) }
                    )
                }
        }
    }
}

class MultipleTripsException() : RuntimeException("Det finnes flere aktive turer")
