package bilboka.core.trips

import bilboka.core.book.domain.EntryType
import bilboka.core.fuelestimation.ConsumptionEstimator
import bilboka.core.mockedEntry
import bilboka.core.trips.domain.Trip
import bilboka.core.vehicle.domain.OdometerUnit
import io.mockk.every
import io.mockk.mockk
import org.assertj.core.api.Assertions.assertThat
import org.assertj.core.data.Offset.offset
import org.junit.jupiter.api.Test
import java.time.LocalDateTime

class TripSummaryTest {

    @Test
    fun summaryWithConsumption() {
        val summary = trip(from = 1000, to = 1100).summarize(estimator())

        assertThat(summary.distanceInKilometers).isEqualTo(100)
        assertThat(summary.liters).isEqualTo(8.0, offset(0.001))
        assertThat(summary.litersPer10Km).isEqualTo(0.8, offset(0.001))
        assertThat(summary.fuelCostNOK).isEqualTo(160.0, offset(0.001))
    }

    @Test
    fun milesAreConverted() {
        val summary = trip(from = 1000, to = 1100, unit = OdometerUnit.MILES).summarize(estimator())

        assertThat(summary.distanceInKilometers).isEqualTo(161)
        assertThat(summary.liters).isEqualTo(8.0, offset(0.001))
        assertThat(summary.litersPer10Km).isEqualTo(0.497, offset(0.001))
    }

    @Test
    fun missingOdometerUnit_onlyLacksConsumptionPerDistance() {
        val summary = trip(from = 1000, to = 1100, unit = null).summarize(estimator())

        assertThat(summary.litersPer10Km).isNull()
        assertThat(summary.liters).isEqualTo(8.0, offset(0.001))
    }

    @Test
    fun noPrices_givesUnknownCost() {
        val summary = trip(from = 1000, to = 1100).summarize(estimator(cost = null))

        assertThat(summary.fuelCostNOK).isNull()
        assertThat(summary.liters).isNotNull()
    }

    @Test
    fun somePricesMissing_usesAveragePrice() {
        val estimator = ConsumptionEstimator(
            listOf(
                fullTank(odo = 1000, day = 1, cost = null),
                fullTank(odo = 1100, day = 2, cost = 160.0),
                fullTank(odo = 1200, day = 3, cost = null)
            )
        )
        val summary = trip(from = 1000, to = 1200).summarize(estimator)

        assertThat(summary.liters).isEqualTo(16.0, offset(0.001))
        assertThat(summary.fuelCostNOK).isEqualTo(320.0, offset(0.001))
    }

    @Test
    fun betweenFillings_isNotExtrapolated() {
        val summary = trip(from = 1000, to = 1100).summarize(estimator())

        assertThat(summary.isExtrapolated).isFalse()
    }

    @Test
    fun afterLastFilling_isExtrapolated() {
        val summary = trip(from = 1050, to = 1150).summarize(estimator())

        assertThat(summary.liters).isEqualTo(8.0, offset(0.001))
        assertThat(summary.isExtrapolated).isTrue()
    }

    @Test
    fun noDistance_givesUnknownConsumptionPerDistance() {
        val summary = trip(from = 1050, to = 1050).summarize(estimator())

        assertThat(summary.distanceInKilometers).isEqualTo(0)
        assertThat(summary.litersPer10Km).isNull()
    }

    @Test
    fun noFuelEntries_onlyHasDistance() {
        val summary = trip(from = 1000, to = 1100).summarize(ConsumptionEstimator(listOf()))

        assertThat(summary.distanceInKilometers).isEqualTo(100)
        assertThat(listOf(summary.liters, summary.litersPer10Km, summary.fuelCostNOK)).containsOnlyNulls()
    }

    @Test
    fun activeTrip_hasNoFigures() {
        val summary = trip(from = 1000, to = null).summarize(estimator())

        assertThat(summary.end).isNull()
        assertThat(summary.distanceInKilometers).isNull()
        assertThat(listOf(summary.liters, summary.litersPer10Km, summary.fuelCostNOK)).containsOnlyNulls()
    }

    private fun trip(from: Int, to: Int?, unit: OdometerUnit? = OdometerUnit.KILOMETERS): Trip {
        return mockk<Trip>().apply {
            every { tripName } returns "Påsketur"
            every { dateTimeStart } returns LocalDateTime.of(2024, 3, 28, 12, 0)
            every { dateTimeEnd } returns to?.let { LocalDateTime.of(2024, 4, 1, 12, 0) }
            every { odometerStart } returns from
            every { odometerEnd } returns to
            every { vehicle.odometerUnit } returns unit
        }
    }

    private fun estimator(cost: Double? = 160.0) = ConsumptionEstimator(
        listOf(
            fullTank(odo = 1000, day = 1, cost = cost),
            fullTank(odo = 1100, day = 2, cost = cost)
        )
    )

    private fun fullTank(odo: Int, day: Int, cost: Double?) = mockedEntry {
        every { type } returns EntryType.FUEL
        every { dateTime } returns LocalDateTime.of(2024, 3, day, 12, 0)
        every { odometer } returns odo
        every { amount } returns 8.0
        every { costNOK } returns cost
        every { isFullTank } returns true
        every { compareTo(any()) } answers { callOriginal() }
    }
}
