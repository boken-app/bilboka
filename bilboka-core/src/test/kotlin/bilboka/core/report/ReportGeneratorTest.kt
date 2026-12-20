package bilboka.core.report

import bilboka.core.book.domain.BookEntry
import bilboka.core.book.domain.EntryType
import bilboka.core.book.domain.EventType
import bilboka.core.book.domain.MaintenanceItem
import bilboka.core.trips.domain.Trip
import bilboka.core.vehicle.domain.OdometerUnit
import io.mockk.every
import io.mockk.mockk
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test
import org.slf4j.LoggerFactory
import java.nio.file.Files
import java.nio.file.Paths
import java.time.LocalDateTime
import kotlin.random.Random.Default.nextInt


internal class ReportGeneratorTest {
    private val logger = LoggerFactory.getLogger(javaClass)

    companion object {
        const val CREATE_FILE = false
        const val FILE_PREFIX = "testrapport"
    }

    @Test
    fun testReport() {
        val report = ReportGenerator().generateReport("En testrapport!", mockEntries())
        saveFile(report)
    }

    @Test
    fun testTripReport() {
        val report = ReportGenerator().generateTripReport("En turrapport!", listOf(mockTrip(), mockTrip(active = true)))
        assertThat(report).isNotEmpty()
        saveFile(report)
    }

    @Test
    fun tripReportEntry() {
        val entry = mockTrip().toReportEntry()

        assertThat(entry.name).isEqualTo("Påsketur")
        assertThat(entry.startDate).isEqualTo("28.03.2024")
        assertThat(entry.endDate).isEqualTo("01.04.2024")
        assertThat(entry.distance).isEqualTo("350")
    }

    @Test
    fun tripReportEntry_milesAreConverted() {
        assertThat(mockTrip(unit = OdometerUnit.MILES).toReportEntry().distance).isEqualTo("563")
    }

    @Test
    fun tripReportEntry_activeTrip() {
        val entry = mockTrip(active = true).toReportEntry()

        assertThat(entry.endDate).isEqualTo("(pågår)")
        assertThat(entry.distance).isEqualTo("-")
    }

    private fun mockTrip(active: Boolean = false, unit: OdometerUnit = OdometerUnit.KILOMETERS): Trip {
        return mockk<Trip>().apply {
            every { tripName } returns "Påsketur"
            every { dateTimeStart } returns LocalDateTime.of(2024, 3, 28, 12, 0)
            every { dateTimeEnd } returns if (active) null else LocalDateTime.of(2024, 4, 1, 12, 0)
            every { odometerStart } returns 1000
            every { odometerEnd } returns if (active) null else 1350
            every { vehicle.odometerUnit } returns unit
            every { distanceInKilometers() } answers { callOriginal() }
        }
    }

    private fun mockEntries(): List<BookEntry> {
        return mutableListOf<BookEntry>().apply {
            repeat(10) {
                mockk<BookEntry>(relaxed = true).apply {
                    every { dateTime } returns LocalDateTime.now().minusDays(nextInt(until = 10).toLong())
                    every { odometer } returns 12345
                    every { type } returns EntryType.FUEL
                    every { amount } returns 34.8
                    every { costNOK } returns 456.9
                    every { maintenanceItem } returns null
                    every { isFullTank } returns true
                }.also { add(it) }
            }
            repeat(4) {
                mockk<BookEntry>(relaxed = true).apply {
                    every { dateTime } returns LocalDateTime.now().minusDays(nextInt(until = 10).toLong())
                    every { odometer } returns 23566
                    every { type } returns EntryType.MAINTENANCE
                    every { amount } returns null
                    every { costNOK } returns 456.9
                    every { maintenanceItem } returns mockk<MaintenanceItem>().apply { every { item } returns "TING" }
                    every { isFullTank } returns true
                    every { comment } returns "Heisann"
                }.also { add(it) }
            }
            repeat(4) {
                mockk<BookEntry>(relaxed = true).apply {
                    every { dateTime } returns LocalDateTime.now().minusDays(nextInt(until = 10).toLong())
                    every { odometer } returns null
                    every { type } returns EntryType.EVENT
                    every { amount } returns null
                    every { event } returns EventType.EU_KONTROLL_OK
                    every { isFullTank } returns null
                    every { comment } returns "Jauda"
                }.also { add(it) }
            }
            mockk<BookEntry>(relaxed = true).apply {
                every { dateTime } returns null
                every { odometer } returns 23566
                every { type } returns EntryType.EVENT
                every { event } returns EventType.SERVICE
                every { comment } returns "Ingen dato her nei"
            }.also { add(it) }
        }.shuffled()
    }

    private fun saveFile(report: ByteArray) {
        if (CREATE_FILE) {
            val filename = Paths.get("build/tmp/test", "report_test")
            Files.createDirectories(filename)

            Files.createTempFile(filename, FILE_PREFIX, ".pdf")
                .let { Files.write(it, report) }
                .also { logger.warn("Generert testfil: $it") }
        }
    }
}
