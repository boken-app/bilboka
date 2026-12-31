package bilboka.core

import bilboka.core.book.Book
import bilboka.core.book.BookEntryChronologyException
import bilboka.core.book.BookEntryException
import bilboka.core.book.DuplicateBookEntryException
import bilboka.core.book.MaintenanceItemMissingException
import bilboka.core.book.OdometerShouldNotBeDecreasingException
import bilboka.core.book.OdometerWayTooLargeException
import bilboka.core.book.domain.EntryType
import bilboka.core.book.domain.EventType
import bilboka.core.report.ReportGenerator
import bilboka.core.trips.TripService
import bilboka.core.vehicle.VehicleService
import bilboka.core.vehicle.domain.FuelType
import bilboka.core.vehicle.domain.Vehicle
import bilboka.integration.autosys.AutosysConfig
import bilboka.integration.autosys.consumer.AkfDatautleveringConsumer
import org.assertj.core.api.Assertions.assertThat
import org.jetbrains.exposed.v1.jdbc.transactions.transaction
import org.junit.jupiter.api.*
import org.junit.jupiter.api.extension.ExtendWith
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.test.context.junit.jupiter.SpringExtension
import java.time.LocalDate
import java.time.LocalDateTime

@SpringBootTest(classes = [VehicleService::class, TripService::class, Book::class, ReportGenerator::class, AkfDatautleveringConsumer::class, AutosysConfig::class])
@ExtendWith(SpringExtension::class)
class CarBookIT : H2Test() {

    @Autowired
    lateinit var vehicleService: VehicleService

    @Autowired
    lateinit var tripService: TripService

    @Autowired
    lateinit var book: Book

    lateinit var vehicle: Vehicle

    @BeforeEach
    fun createVehicle() {
        vehicle = vehicleService.addVehicle("Xc70", fuelType = FuelType.DIESEL)
    }

    @Test
    fun addFuelForXC70_succeeds() {
        book.addFuel(
            vehicle = vehicle,
            odoReading = 1234,
            amount = 12.4,
            costNOK = 22.43,
            source = "test"
        )
        book.addFuel(
            vehicle = vehicle,
            odoReading = 1267,
            amount = 17.4,
            costNOK = 27.43,
            source = "test"
        )

        val vehicle = vehicleService.getVehicle("xc70")
        transaction {
            assertThat(vehicle.lastEntry(EntryType.FUEL)).isNotNull
            assertThat(vehicle.lastEntry(EntryType.FUEL)?.dateTime?.toLocalDate()).isEqualTo(LocalDate.now())
            assertThat(vehicle.lastEntry(EntryType.FUEL)?.odometer).isEqualTo(1267)
        }
    }

    @Test
    fun addFuelForXC70_canAddBackInTime() {
        book.addFuel(
            vehicle = vehicle,
            odoReading = 1234,
            amount = 12.4,
            costNOK = 22.43,
            source = "test"
        )
        book.addFuel(
            dateTime = LocalDateTime.now().minusMonths(1),
            vehicle = vehicle,
            odoReading = 1167,
            amount = 17.4,
            costNOK = 27.43,
            source = "test"
        )

        val vehicle = vehicleService.getVehicle("xc70")
        transaction {
            assertThat(vehicle.lastEntry(EntryType.FUEL)).isNotNull
            assertThat(vehicle.lastEntry(EntryType.FUEL)?.dateTime?.toLocalDate()).isEqualTo(LocalDate.now())
            assertThat(vehicle.lastEntry(EntryType.FUEL)?.odometer).isEqualTo(1234)
        }
    }

    @Test
    fun addFuelForXC70_succeedsAndValidatesOnlyAgainsLatest() {
        vehicle.addTestEntry(odometer = 123456, dateTime = LocalDateTime.now().minusDays(3))
        vehicle.addTestEntry(odometer = 1234, dateTime = LocalDateTime.now().minusDays(2))

        assertDoesNotThrow {
            book.addFuel(
                vehicle = vehicle,
                odoReading = 1235,
                amount = 12.4,
                costNOK = 22.43,
                source = "test"
            )
        }
    }

    @Test
    fun addFuelForXC70_failsAndValidatesOnlyAgainsLatest() {
        vehicle.addTestEntry(odometer = 123456, dateTime = LocalDateTime.now().minusDays(3))
        vehicle.addTestEntry(odometer = 1234, dateTime = LocalDateTime.now().minusDays(4))

        assertThrows<BookEntryChronologyException> {
            book.addFuel(
                vehicle = vehicle,
                odoReading = 1235,
                amount = 12.4,
                costNOK = 22.43,
                source = "test"
            )
        }
    }

    @Test
    fun addFuelForXC70drivingBackwards_fails() {
        book.addFuel(
            vehicle = vehicle,
            odoReading = 1234,
            amount = 12.4,
            costNOK = 22.43,
            source = "test"
        )
        assertThrows<BookEntryChronologyException> {
            book.addFuel(
                vehicle = vehicle,
                odoReading = 1217,
                amount = 17.4,
                costNOK = 27.43,
                source = "test"
            )
        }

        val vehicle = vehicleService.getVehicle("xc70")
        transaction {
            assertThat(vehicle.lastEntry(EntryType.FUEL)).isNotNull
            assertThat(vehicle.lastEntry(EntryType.FUEL)?.dateTime?.toLocalDate()).isEqualTo(LocalDate.now())
            assertThat(vehicle.lastEntry(EntryType.FUEL)?.odometer).isEqualTo(1234)
        }
    }

    @Test
    fun noteStartOfTrip_worksAlsoOnSameOdoAsLastFuel() {
        transaction {
            val fuelEntry = book.addFuel(
                vehicle = vehicle,
                odoReading = 1256,
                amount = 12.4,
                costNOK = 22.43,
                source = "test"
            )

            tripService.startTrip(
                fuelEntry.vehicle,
                "just a trip",
                fuelEntry.odometer!!,
            )
        }

        val vehicle = vehicleService.getVehicle("xc70")
        transaction {
            assertThat(vehicle.lastEntry(EntryType.FUEL)).isNotNull
            assertThat(vehicle.lastEntry(EntryType.EVENT)?.event).isEqualTo(EventType.TRIP_START)
        }
    }

    @Test
    fun noteStartOfTrip_failsWhenNotChronologic() {
        transaction {
            val fuelEntry = book.addFuel(
                vehicle = vehicle,
                odoReading = 1257,
                amount = 12.4,
                costNOK = 22.43,
                source = "test"
            )

            assertThrows<BookEntryChronologyException> {
                tripService.startTrip(
                    fuelEntry.vehicle,
                    "just a trip",
                    1255,
                )
            }
        }
    }

    @Test
    fun canGetLastPrices() {
        val aPrice = book.addFuel(
            vehicle = vehicle,
            odoReading = 1234,
            amount = 12.4,
            costNOK = 22.43,
            source = "test"
        ).pricePerLiter()
        val anotherPrice = book.addFuel(
            vehicle = vehicle,
            odoReading = 1267,
            amount = 17.4,
            costNOK = 27.43,
            source = "test"
        ).pricePerLiter()

        assertThat(book.getLastFuelPrices().map { it.second }).contains(aPrice, anotherPrice)
        assertThat(book.getLastFuelPrices(1, FuelType.DIESEL).map { it.second }).containsExactly(anotherPrice)
        assertThat(book.getLastFuelPrices(1, FuelType.BENSIN).map { it.second }).isEmpty()
    }

    @Test
    fun canEnterAndGetMaintenance() {
        book.addMaintenance(
            vehicle,
            odoReading = 12347,
            maintenanceItem = "BREMSEKLOSSER",
            comment = "Venstre foran",
            amount = 12.4,
            costNOK = 22.43,
            source = "test",
            createIfMissing = true
        )

        assertThat(book.maintenanceItems()).contains("BREMSEKLOSSER")
        transaction {
            assertThat(vehicle.lastMaintenance("BREMSEKLOSSER")?.odometer).isEqualTo(12347)
        }
    }

    @Test
    fun addMaintenance_findsItemByUnnormalizedName() {
        book.addMaintenance(vehicle, "Olje skift", 1000, source = "test", createIfMissing = true)
        book.addMaintenance(vehicle, "olje skift", 2000, source = "test")

        assertThat(book.maintenanceItems()).containsExactly("OLJE_SKIFT")
        transaction {
            assertThat(vehicle.lastMaintenance("olje skift")?.odometer).isEqualTo(2000)
        }
    }

    @Test
    fun addMaintenance_failsWhenItemIsMissing() {
        assertThrows<MaintenanceItemMissingException> {
            book.addMaintenance(vehicle, "PANSER", 1000, source = "test")
        }
    }

    @Test
    fun canEnterComment() {
        book.addComment(
            vehicle,
            comment = "kommentar-test",
            dateTime = LocalDateTime.now().minusDays(2),
            costNOK = 130.0,
            odoReading = 234565,
            source = "test",
        )

        transaction {
            assertThat(vehicle.lastEntry(EntryType.BASIC)?.comment).isEqualTo("kommentar-test")
        }
    }

    @Test
    fun addFuelIncomplete_getsDefaultValues() {
        val before = LocalDateTime.now()
        book.addFuel(vehicle, odoReading = 12356, amount = 12.2, costNOK = null, source = "test")

        transaction {
            val fuelEntry = vehicle.lastEntry(EntryType.FUEL)
            assertThat(fuelEntry?.odometer).isEqualTo(12356)
            assertThat(fuelEntry?.amount).isEqualTo(12.2)
            assertThat(fuelEntry?.costNOK).isNull()
            assertThat(fuelEntry?.pricePerLiter()).isNull()
            assertThat(fuelEntry?.isFullTank).isFalse
            assertThat(fuelEntry?.dateTime).isAfterOrEqualTo(before)
        }
    }

    @Test
    fun canEnterAndGetPKK() {
        val pkkDate = LocalDateTime.now().minusDays(7)
        book.addPKK(vehicle, pkkDate, 12378, null, "places")

        transaction {
            assertThat(vehicle.lastPKK()?.dateTime).isEqualTo(pkkDate)
        }
    }

    @Test
    fun setTankIsFullAt() {
        val entry = book.addFuel(
            vehicle = vehicle,
            odoReading = 1298,
            amount = 12.4,
            costNOK = 22.43,
            source = "test"
        )
        book.setIsFullTank(entry.id.value)

        val vehicle = vehicleService.getVehicle("xc70")
        transaction {
            assertThat(vehicle.lastEntry(EntryType.FUEL)).isNotNull
            assertThat(vehicle.lastEntry(EntryType.FUEL)?.isFullTank).isTrue
            assertThat(vehicle.lastEntry(EntryType.FUEL)?.odometer).isEqualTo(1298)
        }
    }

    @Test
    fun setTankIsFull_whenAlreadyFullAtSameOdometer_isDuplicate() {
        book.addFuel(vehicle, LocalDateTime.now().minusHours(2), 1298, 40.0, 800.0, isFull = true, source = "test")
        val topUp = book.addFuel(vehicle, LocalDateTime.now().minusHours(1), 1298, 2.0, 40.0, source = "test")

        assertThrows<DuplicateBookEntryException> { book.setIsFullTank(topUp.id.value) }
    }

    @Test
    fun setTankIsFull_twiceOnSameEntry_succeeds() {
        val entry = book.addFuel(vehicle, odoReading = 1298, amount = 12.4, costNOK = 224.3, source = "test")
        book.setIsFullTank(entry.id.value)

        assertDoesNotThrow { book.setIsFullTank(entry.id.value) }
    }

    @Test
    fun setTankIsFull_withoutOdometer_fails() {
        val entry = book.addFuel(vehicle, odoReading = null, amount = 40.0, costNOK = 800.0, source = "test")

        assertThrows<BookEntryException> { book.setIsFullTank(entry.id.value) }
    }

    @Test
    fun addFullTank_whenAlreadyFullAtSameOdometer_isDuplicate() {
        book.addFuel(vehicle, LocalDateTime.now().minusHours(2), 1298, 40.0, 800.0, isFull = true, source = "test")

        assertThrows<DuplicateBookEntryException> {
            book.addFuel(vehicle, LocalDateTime.now().minusHours(1), 1298, 2.0, 40.0, isFull = true, source = "test")
        }
    }

    @Test
    fun addFullTank_withoutOdometer_succeeds() {
        assertDoesNotThrow {
            book.addFuel(vehicle, odoReading = null, amount = 40.0, costNOK = 800.0, isFull = true, source = "test")
        }
    }

    @Test
    fun deleteEntry_removesEntry() {
        val entry = book.addFuel(
            vehicle = vehicle,
            odoReading = 1298,
            amount = 12.4,
            costNOK = 22.43,
            source = "test"
        )

        book.deleteEntry(entry.id.value)

        transaction { assertThat(vehicle.lastEntry(EntryType.FUEL)).isNull() }
    }

    @Nested
    inner class Chronology {
        private val now = LocalDateTime.now()

        @BeforeEach
        fun addNeighbours() {
            vehicle.addTestEntry(odometer = 10000, dateTime = now.minusDays(20))
            vehicle.addTestEntry(odometer = 12000, dateTime = now.minusDays(10))
        }

        @Test
        fun historicMaintenanceBetweenNeighbours_succeeds() {
            assertDoesNotThrow {
                book.addMaintenance(vehicle, "OLJE", 11000, dateTime = now.minusDays(15), source = "test", createIfMissing = true)
            }
        }

        @Test
        fun historicMaintenanceAfterLaterEntry_fails() {
            assertThrows<BookEntryChronologyException> {
                book.addMaintenance(vehicle, "OLJE", 12500, dateTime = now.minusDays(15), source = "test", createIfMissing = true)
            }
        }

        @Test
        fun historicMaintenanceBeforeEarlierEntry_fails() {
            assertThrows<BookEntryChronologyException> {
                book.addMaintenance(vehicle, "OLJE", 9000, dateTime = now.minusDays(15), source = "test", createIfMissing = true)
            }
        }

        @Test
        fun historicFuelAfterLaterEntry_fails() {
            assertThrows<BookEntryChronologyException> {
                book.addFuel(vehicle, now.minusDays(15), 12500, 20.0, 400.0, source = "test")
            }
        }

        @Test
        fun commentContradictingNeighbours_fails() {
            assertThrows<BookEntryChronologyException> {
                book.addComment(vehicle, "hei", 9000, source = "test", dateTime = now.minusDays(15))
            }
        }

        @Test
        fun onlyOdometerOrOnlyDate_isNotChecked() {
            assertDoesNotThrow {
                book.addMaintenance(vehicle, "OLJE", 5000, dateTime = null, source = "test", createIfMissing = true)
                book.addComment(vehicle, "hei", null, source = "test", dateTime = now.minusDays(15))
            }
        }

        @Test
        fun sameTimeAsPrevious_succeeds() {
            assertDoesNotThrow {
                book.addFuel(vehicle, now.minusDays(10), 12050, 20.0, 400.0, source = "test")
            }
        }

        @Test
        fun maintenanceOnSameItemAndOdometer_isDuplicate() {
            book.addMaintenance(vehicle, "OLJE", 11000, dateTime = now.minusDays(15), source = "test", createIfMissing = true)

            assertThrows<DuplicateBookEntryException> {
                book.addMaintenance(vehicle, "olje", 11000, dateTime = now.minusDays(14), source = "test")
            }
            assertDoesNotThrow {
                book.addMaintenance(vehicle, "FILTER", 11000, dateTime = now.minusDays(14), source = "test", createIfMissing = true)
            }
        }
    }

    @Nested
    inner class AppendFuel {
        @Test
        fun appendFuelForXC70_succeeds() {
            book.appendFuel(
                vehicle = vehicle,
                odoReading = 12100,
                amount = 12.4,
                costNOK = 22.43,
                source = "test"
            )
            book.appendFuel(
                vehicle = vehicle,
                odoReading = 12200,
                amount = 17.4,
                costNOK = 27.43,
                source = "test"
            )

            val vehicle = vehicleService.getVehicle("xc70")
            transaction {
                assertThat(vehicle.lastEntry(EntryType.FUEL)).isNotNull
                assertThat(vehicle.lastEntry(EntryType.FUEL)?.odometer).isEqualTo(12200)
            }
        }

        @Test
        fun appendFuelForXC70_succeedsAlsoWhenDataMissing() {
            book.appendFuel(
                vehicle = vehicle,
                odoReading = null,
                amount = 12.4,
                costNOK = 22.43,
                source = "test"
            )
            book.appendFuel(
                vehicle = vehicle,
                odoReading = 12200,
                amount = 17.4,
                costNOK = 27.43,
                source = "test"
            )

            val vehicle = vehicleService.getVehicle("xc70")
            transaction {
                assertThat(vehicle.lastEntry(EntryType.FUEL)).isNotNull
                assertThat(vehicle.lastEntry(EntryType.FUEL)?.odometer).isEqualTo(12200)
            }
        }

        @Test
        fun appendFuelForXC70_canNotAppendBackwards() {
            book.appendFuel(
                vehicle = vehicle,
                dateTime = LocalDateTime.now(),
                odoReading = 12100,
                amount = 12.4,
                costNOK = 22.43,
                source = "test"
            )
            assertThrows<OdometerShouldNotBeDecreasingException> {
                book.appendFuel(
                    vehicle = vehicle,
                    dateTime = LocalDateTime.now().minusDays(1),
                    odoReading = 12000,
                    amount = 17.4,
                    costNOK = 27.43,
                    source = "test"
                )
            }

            val vehicle = vehicleService.getVehicle("xc70")
            transaction {
                assertThat(vehicle.lastEntry(EntryType.FUEL)).isNotNull
                assertThat(vehicle.lastEntry(EntryType.FUEL)?.odometer).isEqualTo(12100)
            }
        }

        @Test
        fun appendFuelForXC70_canNotAppendHugelyIncreasingOdometer() {
            book.appendFuel(
                vehicle = vehicle,
                odoReading = 12100,
                amount = 12.4,
                costNOK = 22.43,
                source = "test"
            )
            assertThrows<OdometerWayTooLargeException> {
                book.appendFuel(
                    vehicle = vehicle,
                    odoReading = 120000,
                    amount = 17.4,
                    costNOK = 27.43,
                    source = "test"
                )
            }

            val vehicle = vehicleService.getVehicle("xc70")
            transaction {
                assertThat(vehicle.lastEntry(EntryType.FUEL)).isNotNull
                assertThat(vehicle.lastEntry(EntryType.FUEL)?.odometer).isEqualTo(12100)
            }
        }
    }


}
