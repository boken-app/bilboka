package bilboka.core.fuelestimation

import bilboka.core.book.domain.BookEntry
import bilboka.core.book.domain.EntryType
import bilboka.core.book.domain.sort
import bilboka.core.vehicle.domain.OdometerUnit
import java.time.LocalDateTime

class ConsumptionEstimator(
    entries: Collection<BookEntry>
) {
    private val sortedEntries = SortedEntries(entries)

    fun lastEstimate(odoUnit: OdometerUnit? = null): ConsumptionPointEstimationResult? {
        return estimateOf(TraversableEntries(sortedEntries).atLast(), odoUnit)
    }

    fun estimateAt(
        odo: Int,
        odoUnit: OdometerUnit? = null
    ): ConsumptionPointEstimationResult? {
        val traversableEntries = TraversableEntries(sortedEntries)
        traversableEntries.atFirstAfterOrLastBefore(odo) {
            it.isFullTank == true && it.odometer != null
        }
        return estimateOf(traversableEntries, odoUnit)
    }

    fun closestSpotEstimateBetween(
        firstOdo: Int,
        lastOdo: Int,
        odoUnit: OdometerUnit? = null
    ): ConsumptionPointEstimationResult? {
        val traversableEntries = TraversableEntries(sortedEntries)
        traversableEntries.atFirstAfterOrLastBefore(lastOdo) {
            it.isFullTank == true && it.odometer != null
        }
        return estimateOf(traversableEntries, odoUnit) { (it.odometer ?: firstOdo) > firstOdo }
    }

    fun continousEstimateBetween(
        firstOdo: Int,
        lastOdo: Int,
        odoUnit: OdometerUnit? = null
    ): ContinousEstimationResult? {
        val estimates = estimateRange(firstOdo, lastOdo, odoUnit).takeIf { it.isNotEmpty() } ?: return null
        val first = estimates.first()
        val last = estimates.last()
        // Negativ når strekningen starter eller slutter mellom to fyllinger
        val distanceBefore = first.estimatedFrom.odometer!! - firstOdo
        val distanceAfter = lastOdo - last.estimatedAt.odometer!!

        // Estimater uten pris får gjennomsnittsprisen fra dem som har
        val costs = averagePricePerLiter(estimates)
            ?.let { price -> estimates.map { it.costEstimate ?: (it.amountEstimate * price) } }

        return ContinousEstimationResult(
            odoStart = firstOdo,
            odoEnd = lastOdo,
            amountEstimate = estimates.sumOf { it.amountEstimate }
                .plus(first.amountPerDistance() * distanceBefore)
                .plus(last.amountPerDistance() * distanceAfter),
            costEstimate = costs?.let {
                it.sum()
                    .plus(it.first() / first.estimationDistance() * distanceBefore)
                    .plus(it.last() / last.estimationDistance() * distanceAfter)
            },
            isExtrapolated = distanceBefore > 0 || distanceAfter > 0,
            odometerUnit = first.odometerUnit
        )
    }

    private fun averagePricePerLiter(estimates: List<ConsumptionPointEstimationResult>): Double? {
        val priced = estimates.filter { it.costEstimate != null }
        val amount = priced.sumOf { it.amountEstimate }
        return if (amount > 0) priced.sumOf { it.costEstimate!! } / amount else null
    }

    fun estimateRange(
        firstOdo: Int,
        lastOdo: Int,
        odoUnit: OdometerUnit? = null
    ): List<ConsumptionPointEstimationResult> {
        val fullTanks = sortedEntries.filter { it.isFullTank == true && it.odometer != null }
        val lastIndex = (fullTanks.indexOfFirst { it.odometer!! >= lastOdo }.takeIf { it >= 0 } ?: fullTanks.lastIndex)
            // Den første fulle tanken har ikke noe estimat, så strekninger før den bruker estimatet etter
            .coerceAtLeast(1)
            .coerceAtMost(fullTanks.lastIndex)

        val estimateRange = mutableListOf<ConsumptionPointEstimationResult>()

        for (fullTank in fullTanks.subList(0, lastIndex + 1).asReversed()) {
            if (fullTank.odometer!! < firstOdo && estimateRange.isNotEmpty()) {
                break
            }
            // Estimerer fra alle oppføringene, så delvise fyllinger mellom fulle tanker kommer med
            estimateOf(TraversableEntries(sortedEntries).at(fullTank), odoUnit)?.let { estimateRange.add(it) }
        }

        return estimateRange.reversed()
    }

    fun closestSpotEstimateBetween(
        firstTime: LocalDateTime,
        lastTime: LocalDateTime,
        odoUnit: OdometerUnit? = null
    ): ConsumptionPointEstimationResult? {
        val traversableEntries = TraversableEntries(sortedEntries)
        traversableEntries.atFirstAfterOrLastBefore(lastTime) {
            it.isFullTank == true && it.odometer != null
        }
        return estimateOf(traversableEntries, odoUnit) { (it.dateTime ?: firstTime) > firstTime }
    }

    fun estimateAt(
        dateTime: LocalDateTime,
        odoUnit: OdometerUnit? = null
    ): ConsumptionPointEstimationResult? {
        val traversableEntries = TraversableEntries(sortedEntries)
        traversableEntries.atFirstAfterOrLastBefore(dateTime) {
            it.isFullTank == true && it.dateTime != null
        }
        return estimateOf(traversableEntries, odoUnit)
    }

    private fun estimateOf(
        selectedEntry: TraversableEntries,
        odoUnit: OdometerUnit? = null,
        estimateWhile: (entry: BookEntry) -> Boolean = { false }
    ): ConsumptionPointEstimationResult? {
        var totalAmountFilled = 0.0
        var pricedAmount = 0.0
        var pricedCost = 0.0
        var estimateFrom: BookEntry? = null
        var estimateTo: BookEntry? = null
        val traversable = TraversableEntries.of(selectedEntry)

        while (traversable.hasCurrent() && estimateFrom == null) {
            traversable.current().apply {
                if (isFullTank == true && odometer != null) {
                    if (estimateTo == null) {
                        estimateTo = this
                    } else if (!estimateWhile(this)) { // Continue estimation further back if still true
                        estimateFrom = this
                    }
                }

                if (type == EntryType.FUEL && amount != null && estimateFrom == null && estimateTo != null) {
                    totalAmountFilled += amount ?: 0.0
                    costNOK?.let {
                        pricedCost += it
                        pricedAmount += amount ?: 0.0
                    }
                }
            }
            traversable.previous()
        }

        if (estimateFrom != null) {
            return ConsumptionPointEstimationResult(
                amountEstimate = totalAmountFilled,
                // Fyllinger uten pris får gjennomsnittsprisen fra dem som har
                costEstimate = pricedCost.takeIf { pricedAmount > 0 }
                    ?.plus((totalAmountFilled - pricedAmount) * pricedCost / pricedAmount),
                estimatedAt = estimateTo!!,
                estimatedFrom = estimateFrom!!,
                odometerUnit = odoUnit
            )
        }

        return null
    }
}

class SortedEntries(
    source: Collection<BookEntry>
) : ArrayList<BookEntry>(source.sort())

class TraversableEntries(
    private val sortedContent: SortedEntries
) : Collection<BookEntry> {
    private var cursor = -1

    constructor(unsortedContent: Collection<BookEntry>) : this(SortedEntries(unsortedContent))

    companion object {
        fun of(other: TraversableEntries): TraversableEntries {
            return TraversableEntries(other.sortedContent).apply {
                cursor = other.cursor
            }
        }
    }

    override val size: Int
        get() = sortedContent.size

    override fun isEmpty(): Boolean {
        return sortedContent.isEmpty()
    }

    override fun iterator(): Iterator<BookEntry> {
        return sortedContent.iterator()
    }

    override fun containsAll(elements: Collection<BookEntry>): Boolean {
        return sortedContent.containsAll(elements)
    }

    override fun contains(element: BookEntry): Boolean {
        return sortedContent.contains(element)
    }

    fun atFirstAfterOrLastBefore(odo: Int, condition: (entry: BookEntry) -> Boolean = { true }): BookEntry? {
        return atFirstAfter(odo, condition) ?: atLastBefore(odo, condition)
    }

    fun atFirstAfterOrLastBefore(
        dateTime: LocalDateTime,
        condition: (entry: BookEntry) -> Boolean = { true }
    ): BookEntry? {
        return atFirstAfter(dateTime, condition) ?: atLastBefore(dateTime, condition)
    }

    fun atFirstAfter(odo: Int, condition: (entry: BookEntry) -> Boolean = { true }): BookEntry? {
        atStart()
        while (hasNext()) {
            next()
            if ((current().odometer ?: odo) >= odo && condition(current())) {
                return current()
            }
        }
        next()
        return null
    }

    fun atFirstAfter(dateTime: LocalDateTime, condition: (entry: BookEntry) -> Boolean = { true }): BookEntry? {
        atStart()
        while (hasNext()) {
            next()
            if ((current().dateTime ?: dateTime) >= dateTime && condition(current())) {
                return current()
            }
        }
        next()
        return null
    }

    fun atLastBefore(odo: Int, condition: (entry: BookEntry) -> Boolean = { true }): BookEntry? {
        atEnd()
        while (hasPrevious()) {
            previous()
            if ((current().odometer ?: odo) <= odo && condition(current())) {
                return current()
            }
        }
        previous()
        return null
    }

    fun atLastBefore(dateTime: LocalDateTime, condition: (entry: BookEntry) -> Boolean = { true }): BookEntry? {
        atEnd()
        while (hasPrevious()) {
            previous()
            if ((current().dateTime ?: dateTime) <= dateTime && condition(current())) {
                return current()
            }
        }
        previous()
        return null
    }

    fun current() = sortedContent[cursor]
    fun previous(): BookEntry? {
        cursor--
        return if (hasCurrent()) {
            current()
        } else null
    }

    fun next(): BookEntry? {
        cursor++
        return if (hasCurrent()) {
            current()
        } else null
    }

    fun hasCurrent(): Boolean {
        return cursor in 0..sortedContent.lastIndex
    }

    fun hasPrevious() = cursor > 0
    fun hasNext() = cursor < sortedContent.lastIndex
    fun atLast(): TraversableEntries {
        cursor = sortedContent.lastIndex
        return this
    }

    fun at(entry: BookEntry): TraversableEntries {
        cursor = sortedContent.indexOf(entry)
        return this
    }

    fun atFirst(): TraversableEntries {
        cursor = 0
        return this
    }

    fun atEnd(): TraversableEntries {
        cursor = sortedContent.lastIndex + 1
        return this
    }

    fun atStart(): TraversableEntries {
        cursor = -1
        return this
    }
}
