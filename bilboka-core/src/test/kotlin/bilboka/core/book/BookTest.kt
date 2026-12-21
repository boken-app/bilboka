package bilboka.core.book

import bilboka.core.H2Test
import bilboka.core.book.domain.BookEntry
import bilboka.core.book.domain.EntryType
import bilboka.core.book.domain.EventType
import bilboka.core.report.ReportGenerator
import bilboka.core.vehicle.domain.OdometerUnit
import bilboka.core.vehicle.domain.Vehicle
import io.mockk.every
import io.mockk.impl.annotations.InjectMockKs
import io.mockk.impl.annotations.MockK
import io.mockk.junit5.MockKExtension
import io.mockk.slot
import org.assertj.core.api.Assertions.assertThat
import org.jetbrains.exposed.v1.jdbc.transactions.transaction
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Nested
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.extension.ExtendWith
import java.time.LocalDateTime

@ExtendWith(MockKExtension::class)
class BookTest : H2Test() {

    @MockK
    lateinit var reportGenerator: ReportGenerator

    @InjectMockKs
    lateinit var book: Book

    @Nested
    inner class Reports {
        private val reportedEntries = slot<List<BookEntry>>()
        private lateinit var testVehicle: Vehicle

        @BeforeEach
        fun setupData() {
            every { reportGenerator.generateReport(any(), capture(reportedEntries)) } returns "rapport".toByteArray()
            testVehicle = transaction {
                Vehicle.new {
                    this.name = "test"
                    this.odometerUnit = OdometerUnit.KILOMETERS
                }
            }
            addEntry(EntryType.EVENT, EventType.TRIP_START)
            addEntry(EntryType.EVENT, EventType.TRIP_END)
        }

        @Test
        fun reportsDoNotContainTripEntries() {
            addEntry(EntryType.FUEL)
            addEntry(EntryType.EVENT, EventType.SERVICE)

            transaction { book.getReport(testVehicle) }
            assertThat(reportedEntries.captured.map { it.event }).containsExactlyInAnyOrder(null, EventType.SERVICE)

            transaction { book.getReport(testVehicle, entryTime.year) }
            assertThat(reportedEntries.captured.map { it.event }).containsExactlyInAnyOrder(null, EventType.SERVICE)

            transaction { book.getMaintenanceReport(testVehicle) }
            assertThat(reportedEntries.captured.map { it.event }).containsExactly(EventType.SERVICE)
        }

        @Test
        fun onlyTripEntries_givesNoReport() {
            assertThat(transaction { book.getReport(testVehicle) }).isNull()
        }

        private val entryTime = LocalDateTime.now().minusDays(10)

        private fun addEntry(type: EntryType, event: EventType? = null) {
            transaction {
                BookEntry.new {
                    this.dateTime = entryTime
                    this.type = type
                    this.event = event
                    this.odometer = 2000
                    this.vehicle = testVehicle
                    this.source = "test"
                }
            }
        }
    }

}
