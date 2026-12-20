package bilboka.core.report

import bilboka.core.book.domain.BookEntry
import bilboka.core.book.domain.EntryType
import bilboka.core.book.domain.EventType
import bilboka.core.book.domain.MaintenanceItem
import bilboka.core.trips.TripSummary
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
        val report = ReportGenerator().generateTripReport("En turrapport!", listOf(trip, activeTrip))
        assertThat(report).isNotEmpty()
        saveFile(report)
    }

    @Test
    fun tripReportEntry() {
        val entry = trip.toReportEntry()

        assertThat(entry.name).isEqualTo("Påsketur")
        assertThat(entry.startDate).isEqualTo("28.03.2024")
        assertThat(entry.endDate).isEqualTo("01.04.2024")
        assertThat(entry.distance).isEqualTo("350")
        assertThat(entry.liters).isEqualTo("28,4")
        assertThat(entry.litersPer10Km).isEqualTo("0,81")
        assertThat(entry.fuelCostNOK).isEqualTo("568")
    }

    @Test
    fun tripReportEntry_activeTrip() {
        val entry = activeTrip.toReportEntry()

        assertThat(entry.endDate).isEqualTo("(pågår)")
        assertThat(listOf(entry.distance, entry.liters, entry.litersPer10Km, entry.fuelCostNOK)).containsOnly("-")
    }

    private val trip = TripSummary(
        name = "Påsketur",
        start = LocalDateTime.of(2024, 3, 28, 12, 0),
        end = LocalDateTime.of(2024, 4, 1, 12, 0),
        distanceInKilometers = 350,
        liters = 28.42,
        litersPer10Km = 0.812,
        fuelCostNOK = 568.4
    )

    private val activeTrip = TripSummary(name = "Sommertur", start = LocalDateTime.of(2024, 7, 1, 12, 0))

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
