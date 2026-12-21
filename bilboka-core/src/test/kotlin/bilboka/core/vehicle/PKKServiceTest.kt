package bilboka.core.vehicle

import bilboka.core.H2Test
import bilboka.core.addTestEntry
import bilboka.core.book.Book
import bilboka.core.book.BookEntryChronologyException
import bilboka.core.book.domain.BookEntry
import bilboka.core.book.domain.EntryType
import bilboka.core.book.domain.EventType
import bilboka.core.vehicle.domain.OdometerUnit
import bilboka.core.vehicle.domain.Vehicle
import bilboka.integration.autosys.dto.Kjoretoydata
import io.mockk.every
import io.mockk.mockk
import org.assertj.core.api.Assertions.assertThat
import org.jetbrains.exposed.v1.jdbc.transactions.transaction
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import java.time.LocalDate
import java.time.LocalDateTime

class PKKServiceTest : H2Test() {

    private val vehicleService = mockk<VehicleService>()
    private val pkkService = PKKService(vehicleService, Book(mockk()))

    private val sistGodkjent = LocalDate.now().minusDays(10)
    private lateinit var testVehicle: Vehicle
    private lateinit var pkkEntry: BookEntry

    @BeforeEach
    fun setupData() {
        every { vehicleService.getAutosysKjoretoydata(any<Vehicle>()) } returns mockk<Kjoretoydata>().apply {
            every { periodiskKjoretoyKontroll?.sistGodkjent } returns sistGodkjent
        }
        testVehicle = transaction {
            Vehicle.new {
                this.name = "test"
                this.tegnkombinasjonVisning = "AB 1234"
                this.odometerUnit = OdometerUnit.KILOMETERS
            }
        }
        pkkEntry = testVehicle.addTestEntry(
            EntryType.EVENT,
            odometer = 2000,
            dateTime = LocalDateTime.now().minusYears(2),
            event = EventType.EU_KONTROLL_OK
        )
    }

    @Test
    fun pkkIsUpdated_doesNothing() {
        testVehicle.addTestEntry(
            EntryType.EVENT,
            odometer = 2500,
            dateTime = sistGodkjent.atStartOfDay(),
            event = EventType.EU_KONTROLL_OK
        )

        assertThat(pkkService.refreshPKK(testVehicle, 3000, null, "test")).isNull()
    }

    @Test
    fun noPkkInAutosys_doesNothing() {
        every { vehicleService.getAutosysKjoretoydata(any<Vehicle>()) } returns mockk<Kjoretoydata>().apply {
            every { periodiskKjoretoyKontroll } returns null
        }

        assertThat(pkkService.refreshPKK(testVehicle, 3000, null, "test")).isNull()
    }

    @Test
    fun pkkIsNotUpdated_updates() {
        val refreshed = pkkService.refreshPKK(testVehicle, 3000, null, "test")

        assertThat(refreshed?.dateTime?.toLocalDate()).isEqualTo(sistGodkjent)
        assertThat(refreshed?.odometer).isEqualTo(3000)
        assertThat(refreshed?.source).isEqualTo("test|autosys")
        transaction {
            assertThat(testVehicle.lastPKK()?.dateTime).isEqualTo(refreshed?.dateTime)
        }
    }

    @Test
    fun pkkIsNotEnteredBefore_updates() {
        transaction { BookEntry[pkkEntry.id].delete() }

        val refreshed = pkkService.refreshPKK(testVehicle, 3000, null, "test")

        assertThat(refreshed?.dateTime?.toLocalDate()).isEqualTo(sistGodkjent)
        assertThat(refreshed?.odometer).isEqualTo(3000)
    }

    @Test
    fun pkkIsNotUpdated_failsWhenNonsenseOdo() {
        assertThrows<BookEntryChronologyException> {
            pkkService.refreshPKK(testVehicle, 1000, null, "test")
        }
    }
}
