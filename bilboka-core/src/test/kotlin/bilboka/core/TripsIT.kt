package bilboka.core

import bilboka.core.book.Book
import bilboka.core.book.domain.EventType
import bilboka.core.report.ReportGenerator
import bilboka.core.trips.domain.Trip
import bilboka.core.vehicle.VehicleService
import bilboka.core.vehicle.domain.FuelType
import bilboka.core.vehicle.domain.Vehicle
import bilboka.integration.autosys.AutosysConfig
import bilboka.integration.autosys.consumer.AkfDatautleveringConsumer
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import org.assertj.core.api.Assertions.assertThat
import org.jetbrains.exposed.v1.jdbc.transactions.transaction
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.extension.ExtendWith
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.test.context.junit.jupiter.SpringExtension
import java.time.LocalDateTime

@SpringBootTest(classes = [VehicleService::class, TripService::class, Book::class, ReportGenerator::class, AkfDatautleveringConsumer::class, AutosysConfig::class])
@ExtendWith(SpringExtension::class)
class TripsIT : H2Test() {

    @Autowired
    lateinit var tripService: TripService

    @Autowired
    lateinit var vehicleService: VehicleService

    @Autowired
    lateinit var book: Book

    lateinit var vehicle: Vehicle

    @BeforeEach
    fun createVehicle() {
        vehicle = vehicleService.addVehicle("Xc70", fuelType = FuelType.DIESEL)
    }

    @Test
    fun startAndEndTrip_succeeds() {
        val trip = tripService.startTrip(vehicle, "En test-tur", 100)
        assertThat(trip.odometerStart).isEqualTo(100)
        assertThat(trip.dateTimeStart).isNotNull()
        assertThat(trip.odometerEnd).isNull()
        assertThat(trip.dateTimeEnd).isNull()
        assertThat(trip.tripName).isEqualTo("En test-tur")

        trip.end(200)
        assertThat(trip.odometerEnd).isEqualTo(200)
        assertThat(trip.dateTimeEnd).isNotNull()
        assertThat(trip.dateTimeEnd).isAfterOrEqualTo(trip.dateTimeStart)
    }

    @Test
    fun getActiveTrip() {
        val createdTrip = tripService.startTrip(vehicle, "En test-tur", 100)
        val activeTrip = tripService.getActiveTrip(vehicle)

        assertThat(activeTrip?.id).isEqualTo(createdTrip.id)

        activeTrip?.end(200)

        assertThat(tripService.getActiveTrip(vehicle)).isNull()
    }

    @Test
    fun endActiveTrip() {
        val createdTrip = tripService.startTrip(vehicle, "En test-tur", 100)
        val endedTrip = tripService.endCurrentTrip(vehicle, 200)

        assertThat(endedTrip?.id).isEqualTo(createdTrip.id)
        assertThat(tripService.getActiveTrip(vehicle)).isNull()
    }

    @Test
    fun entriesAreCreated() {
        tripService.startTrip(vehicle, "En test-tur", 100)
        tripService.endCurrentTrip(vehicle, 200)

        transaction {
            assertThat(vehicle.bookEntries.find { it.event == EventType.TRIP_START && it.odometer == 100 }).isNotNull
            assertThat(vehicle.bookEntries.find { it.event == EventType.TRIP_END && it.odometer == 200 }).isNotNull
        }
    }

    @Test
    fun tripReport() {
        val reportGenerator = mockk<ReportGenerator>()
        every { reportGenerator.generateTripReport(any(), any()) } returns "rapport".toByteArray()
        val tripService = TripService(book, reportGenerator)

        val otherVehicle = vehicleService.addVehicle("Annen bil", fuelType = FuelType.DIESEL)
        addTrip(vehicle, "Nyttårstur", 100, LocalDateTime.of(2022, 12, 30, 12, 0))
        addTrip(vehicle, "Sommertur", 300, LocalDateTime.of(2023, 7, 1, 12, 0))
        addTrip(otherVehicle, "Feil bil", 100, LocalDateTime.of(2023, 7, 1, 12, 0))

        assertThat(tripService.getTripReport(vehicle)).isNotEmpty()
        reportGenerator.verifyReported("Turrapport for xc70", "Nyttårstur", "Sommertur")

        // Turer hører til året de startet
        assertThat(tripService.getTripReport(vehicle, 2022)).isNotEmpty()
        reportGenerator.verifyReported("Turrapport for 2022, xc70", "Nyttårstur")
        assertThat(tripService.getTripReport(vehicle, 2023)).isNotEmpty()
        reportGenerator.verifyReported("Turrapport for 2023, xc70", "Sommertur")

        assertThat(tripService.getTripReport(vehicle, 2021)).isNull()
    }

    private fun addTrip(vehicle: Vehicle, name: String, odo: Int, start: LocalDateTime) {
        tripService.startTrip(vehicle, name, odo, dateTime = start)
        tripService.endCurrentTrip(vehicle, odo + 100, dateTime = start.plusDays(4))
    }

    private fun ReportGenerator.verifyReported(expectedHeader: String, vararg tripNames: String) {
        verify(exactly = 1) {
            generateTripReport(
                match { it.startsWith(expectedHeader) },
                match<List<Trip>> { trips -> transaction { trips.map { it.tripName } } == tripNames.toList() }
            )
        }
    }

}
