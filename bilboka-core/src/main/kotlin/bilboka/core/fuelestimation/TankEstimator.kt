package bilboka.core.fuelestimation

import bilboka.core.ImpossibleBilbokaActionException
import bilboka.core.book.domain.BookEntry
import bilboka.core.book.domain.EntryType
import bilboka.core.book.domain.sort
import kotlin.math.abs
import kotlin.math.pow
import kotlin.math.sqrt

/**
 * Estimerer nivået på tanken ut fra siste fulle tank, fyllingene etter den og forbruket.
 *
 * Usikkerheten i nivået kommer av usikkerheten i forbruket, som vokser med hvor mye som er brukt siden siste fulle
 * tank. Når nivået må klippes fordi det går under tom eller over full, stemmer ikke estimatet med fyllingene, og
 * det som klippes bort legges til usikkerheten.
 */
object TankEstimator {
    /** Hvor mange av de siste strekningene mellom fulle tanker forbruket beregnes fra */
    private const val CONSUMPTION_SEGMENTS = 5

    /** Hvor mange strekninger som trengs for å beregne variasjonen i forbruket */
    private const val MIN_SEGMENTS_FOR_VARIATION = 3

    /** Relativ usikkerhet i forbruket når det er for få strekninger til å beregne variasjonen */
    private const val DEFAULT_CONSUMPTION_UNCERTAINTY = 0.15
    private const val MIN_CONSUMPTION_UNCERTAINTY = 0.05

    /** Hvor mye en «full» tank kan variere, i liter. Gjør forbruk målt over korte strekninger mer usikkert. */
    private const val FULL_TANK_SLACK_LITERS = 2.0

    fun estimate(entries: Collection<BookEntry>, tankVolume: Double, currentOdo: Int): TankEstimateResult? {
        val sortedEntries = entries.sort()
        val fullTanks = sortedEntries.fullTanks()
        val lastFull = sortedEntries.lastOrNull { it in fullTanks } ?: return null
        val lastFullOdo = lastFull.odometer!!

        val consumption = ConsumptionEstimator(entries)
            .estimateRange(0, lastFullOdo)
            .takeLast(CONSUMPTION_SEGMENTS)
            .let { consumptionOf(it) } ?: return null

        val drivenSinceLastFull = (currentOdo - lastFullOdo)
            .also { if (it < 0) throw TankEstimationException("Estimatpunkt angitt til å være før siste full tank") }
        val level = sortedEntries.levelSince(lastFull, consumption.perDistance, currentOdo, tankVolume)
        val uncertaintyLiters = consumption.relativeUncertainty * consumption.perDistance * drivenSinceLastFull +
                level.contradictedLiters

        val litersFromEmpty = litersFromEmpty(tankVolume, level.litersFromFull)
        return TankEstimateResult(
            fillRatio = litersFromEmpty / tankVolume,
            litersFromFull = level.litersFromFull,
            litersFromEmpty = litersFromEmpty,
            distanceFromEmpty = litersFromEmpty / consumption.perDistance,
            uncertaintyLiters = uncertaintyLiters,
            accuracy = (1 - uncertaintyLiters / tankVolume).coerceIn(0.0, 1.0)
        )
    }

    /**
     * Forbruket er snittet av strekningene, vektet med distansen. Usikkerheten er variasjonen mellom dem, men
     * aldri mindre enn det en upresis full tank utgjør av mengden.
     */
    private fun consumptionOf(estimates: List<ConsumptionPointEstimationResult>): Consumption? {
        val distance = estimates.sumOf { it.estimationDistance() }
        val amount = estimates.sumOf { it.amountEstimate }
        if (distance <= 0 || amount <= 0) {
            return null
        }
        val perDistance = amount / distance
        val variation = if (estimates.size < MIN_SEGMENTS_FOR_VARIATION) {
            DEFAULT_CONSUMPTION_UNCERTAINTY
        } else {
            sqrt(estimates.sumOf { it.estimationDistance() * (it.amountPerDistance() - perDistance).pow(2) } / distance) /
                    perDistance
        }
        return Consumption(
            perDistance = perDistance,
            relativeUncertainty = maxOf(MIN_CONSUMPTION_UNCERTAINTY, variation, FULL_TANK_SLACK_LITERS / amount)
        )
    }

    private fun List<BookEntry>.levelSince(
        lastFull: BookEntry,
        consumptionPerDistance: Double,
        estimationPointOdo: Int,
        tankVolume: Double
    ): Level {
        var leftToFull = 0.0
        var contradicted = 0.0
        var lastOdometer = lastFull.odometer!!

        fun keepWithinTank() {
            val within = leftToFull.coerceIn(0.0, tankVolume)
            contradicted += abs(leftToFull - within)
            leftToFull = within
        }

        filter { it > lastFull }.forEach {
            it.odometer?.let { odoAtCurrent ->
                leftToFull += (odoAtCurrent - lastOdometer) * consumptionPerDistance
                keepWithinTank()
                lastOdometer = odoAtCurrent
            }
            if (it.type == EntryType.FUEL) {
                leftToFull -= it.amount ?: 0.0
                keepWithinTank()
            }
        }
        leftToFull += (estimationPointOdo - lastOdometer) * consumptionPerDistance
        keepWithinTank()
        return Level(litersFromFull = leftToFull, contradictedLiters = contradicted)
    }

    private fun litersFromEmpty(tankVolume: Double, litersFromFull: Double): Double {
        return (tankVolume - litersFromFull)
            .also { if (it < 0) throw TankEstimationException("Estimert forbruk er strørre enn angitt tankvolum") }
    }

    private class Consumption(val perDistance: Double, val relativeUncertainty: Double)

    /** [contradictedLiters] er det som måtte klippes bort for å holde nivået mellom tom og full tank. */
    private class Level(val litersFromFull: Double, val contradictedLiters: Double)
}

data class TankEstimateResult(
    val fillRatio: Double,
    val litersFromFull: Double,
    val litersFromEmpty: Double,
    val distanceFromEmpty: Double,
    /** Omtrentlig usikkerhet i nivået, i liter */
    val uncertaintyLiters: Double,
    /** 1 minus usikkerheten som andel av tanken. 1 er eksakt, rett etter en full tank. */
    val accuracy: Double
) {
    fun percentFull(): Double {
        return fillRatio * 100
    }
}

class TankEstimationException(message: String) : ImpossibleBilbokaActionException(message)
