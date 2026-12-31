package bilboka.core.trips

import bilboka.core.fuelestimation.ConsumptionEstimator
import bilboka.core.trips.domain.Trip
import java.time.LocalDateTime

/** Nøkkeltall for en tur. Verdier som ikke kan beregnes er null. */
data class TripSummary(
    val name: String,
    val start: LocalDateTime,
    val end: LocalDateTime? = null,
    val distanceInKilometers: Int? = null,
    val liters: Double? = null,
    val litersPer10Km: Double? = null,
    val fuelCostNOK: Double? = null,
    /** Om forbruket er anslått for strekning utenfor fyllingene */
    val isExtrapolated: Boolean = false
)

fun Trip.summarize(estimator: ConsumptionEstimator): TripSummary {
    val unit = vehicle.odometerUnit
    val consumption = odometerEnd?.let { estimator.continousEstimateBetween(odometerStart, it, unit) }
    return TripSummary(
        name = tripName,
        start = dateTimeStart,
        end = dateTimeEnd,
        distanceInKilometers = odometerEnd?.minus(odometerStart)
            ?.let { unit?.convertToKilometers(it) ?: it },
        liters = consumption?.amountEstimate?.takeIf { it.isFinite() },
        litersPer10Km = consumption?.litersPer10Km(),
        fuelCostNOK = consumption?.costEstimate?.takeIf { it.isFinite() },
        isExtrapolated = consumption?.isExtrapolated == true
    )
}
