package bilboka.core.fuelestimation

import bilboka.core.book.domain.BookEntry
import bilboka.core.vehicle.domain.OdometerUnit
import java.time.Period

interface FuelEstimationResult {
    val odometerUnit: OdometerUnit?
    val amountEstimate: Double

    /** Null når ingen av fyllingene har pris */
    val costEstimate: Double?

    /** Om estimatet dekker strekning utenfor fyllingene det er målt mellom */
    val isExtrapolated: Boolean
    fun estimationDistance(): Int

    fun amountPerDistance(): Double {
        return amountEstimate / estimationDistance()
    }

    fun costPerDistance(): Double? {
        return costEstimate?.div(estimationDistance())
    }

    /** Null når bilen mangler enhet for kilometerstand, eller estimatet ikke har noen distanse */
    fun litersPer10Km(): Double? {
        if (estimationDistance() <= 0) return null
        return odometerUnit?.run {
            amountPerDistance() * (10 / conversionToKilometers())
        }?.takeIf { it.isFinite() }
    }
}

data class ConsumptionPointEstimationResult(
    val estimatedAt: BookEntry,
    val estimatedFrom: BookEntry,
    override val amountEstimate: Double,
    override val costEstimate: Double? = null,
    override val odometerUnit: OdometerUnit?
) : FuelEstimationResult {
    override val isExtrapolated = false

    val estimationPeriod = estimatedFrom.dateTime?.let { from ->
        estimatedAt.dateTime?.let { to ->
            Period.between(
                from.toLocalDate(),
                to.toLocalDate()
            )
        }
    }

    override fun estimationDistance(): Int {
        return estimatedAt.odometer!! - estimatedFrom.odometer!!
    }
}

data class ContinousEstimationResult(
    val odoStart: Int,
    val odoEnd: Int,
    override val costEstimate: Double? = null,
    override val amountEstimate: Double,
    override val isExtrapolated: Boolean = false,
    override val odometerUnit: OdometerUnit?
) : FuelEstimationResult {
    override fun estimationDistance(): Int {
        return odoEnd - odoStart
    }
}
