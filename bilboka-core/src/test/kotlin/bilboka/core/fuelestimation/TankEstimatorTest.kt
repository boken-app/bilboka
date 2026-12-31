package bilboka.core.fuelestimation

import bilboka.core.book.domain.BookEntry
import bilboka.core.book.domain.EntryType
import io.mockk.every
import io.mockk.mockk
import org.assertj.core.api.Assertions.assertThat
import org.assertj.core.data.Offset.offset
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows

class TankEstimatorTest {

    private var lastFullAt: Int = 0

    private val entriesGivingTwoLitersPerUnit = listOf(
        bookEntryWhere {
            every { type } returns EntryType.FUEL
            every { odometer } returns 1000
            every { isFullTank } returns true
        },
        bookEntryWhere {
            every { type } returns EntryType.FUEL
            every { odometer } returns 1050.also { lastFullAt = it }
            every { amount } returns 100.0
            every { isFullTank } returns true
        },
    )

    private val entriesGivingTwoLitersPerUnitWith10LiterExtraFilled = listOf(
        bookEntryWhere {
            every { type } returns EntryType.FUEL
            every { odometer } returns 1000
            every { isFullTank } returns true
        },
        bookEntryWhere {
            every { type } returns EntryType.FUEL
            every { odometer } returns 1050.also { lastFullAt = it }
            every { amount } returns 100.0
            every { isFullTank } returns true
        },
        bookEntryWhere {
            every { type } returns EntryType.FUEL
            every { odometer } returns 1060
            every { amount } returns 10.0
            every { isFullTank } returns false
        },
    )

    @Test
    fun estimateNullWithoutData() {
        assertThat(TankEstimator.estimate(emptyList(), 10.0, 1000)).isNull()
    }

    @Test
    fun twoLitersPerDistance_consumes20LitersAfter10Distance() {
        val estimate = TankEstimator.estimate(entriesGivingTwoLitersPerUnit, 90.0, lastFullAt + 10)
        assertThat(estimate).isNotNull
        assertThat(estimate?.litersFromFull).isEqualTo(20.0)
    }

    @Test
    fun twoLitersPerDistanceAnd90LiterTank_consumes60LitersAndHas30LeftAfter30Distance() {
        val estimate =
            TankEstimator.estimate(entries = entriesGivingTwoLitersPerUnit, 90.0, currentOdo = lastFullAt + 30)
        assertThat(estimate).isNotNull
        assertThat(estimate?.litersFromFull).isEqualTo(60.0)
        assertThat(estimate?.litersFromEmpty).isEqualTo(30.0)
    }

    @Test
    fun twoLitersPerDistanceAnd80LiterTank_consumes60LitersAndHas25PercentLeftAfter30Distance() {
        val estimate =
            TankEstimator.estimate(entries = entriesGivingTwoLitersPerUnit, 80.0, currentOdo = lastFullAt + 30)
        assertThat(estimate).isNotNull
        assertThat(estimate?.litersFromFull).isEqualTo(60.0)
        assertThat(estimate?.percentFull()).isEqualTo(25.0)
    }

    @Test
    fun twoLitersPerDistanceAnd90LiterTank_consumes60LitersAndHas15DistanceLeftAfter30Distance() {
        val estimate =
            TankEstimator.estimate(entries = entriesGivingTwoLitersPerUnit, 90.0, currentOdo = lastFullAt + 30)
        assertThat(estimate?.distanceFromEmpty).isEqualTo(15.0)
    }

    @Test
    fun filledAfterLastFullTank_addsThatToTankEstimate() {
        val estimate =
            TankEstimator.estimate(
                entries = entriesGivingTwoLitersPerUnitWith10LiterExtraFilled,
                80.0,
                currentOdo = lastFullAt + 30
            )
        assertThat(estimate).isNotNull
        assertThat(estimate?.litersFromFull).isEqualTo(50.0)
        assertThat(estimate?.litersFromEmpty).isEqualTo(30.0)
    }

    @Test
    fun odoBeforeLastFull_throwsException() {
        assertThrows<TankEstimationException> {
            TankEstimator.estimate(
                entriesGivingTwoLitersPerUnit,
                90.0,
                lastFullAt - 10
            )
        }
    }

    @Test
    fun odoAfterEmpty_givesEmptyTank() {
        assertThat(
            TankEstimator.estimate(
                entriesGivingTwoLitersPerUnit,
                90.0,
                lastFullAt + 50
            )?.litersFromEmpty
        ).isEqualTo(0.0)
    }

    @Test
    fun lotsOfFillingsGiveLowAccuracy() {
        val estimate =
            TankEstimator.estimate(
                entries = listOf(
                    bookEntryWhere {
                        every { type } returns EntryType.FUEL
                        every { odometer } returns 1000
                        every { isFullTank } returns true
                    },
                    bookEntryWhere {
                        every { type } returns EntryType.FUEL
                        every { odometer } returns 1050.also { lastFullAt = it }
                        every { amount } returns 5.0
                        every { isFullTank } returns true
                    },
                    bookEntryWhere {
                        every { type } returns EntryType.FUEL
                        every { odometer } returns 1060
                        every { amount } returns 10.0
                        every { isFullTank } returns false
                    },
                    bookEntryWhere {
                        every { type } returns EntryType.FUEL
                        every { odometer } returns 2160
                        every { amount } returns 100.0
                        every { isFullTank } returns false
                    },
                    bookEntryWhere {
                        every { type } returns EntryType.FUEL
                        every { odometer } returns 3160
                        every { amount } returns 100.0
                        every { isFullTank } returns false
                    },
                    bookEntryWhere {
                        every { type } returns EntryType.FUEL
                        every { odometer } returns 4360
                        every { amount } returns 100.0
                        every { isFullTank } returns false
                    },
                ),
                120.0,
                currentOdo = 4370
            )
        assertThat(estimate).isNotNull
        assertThat(estimate?.accuracy).isLessThan(0.5)
    }

    @Test
    fun littleFillingsGiveHighAccuracy() {
        val estimate = TankEstimator.estimate(
            listOf(
                bookEntryWhere {
                    every { type } returns EntryType.FUEL
                    every { odometer } returns 1000
                    every { isFullTank } returns true
                },
                bookEntryWhere {
                    every { type } returns EntryType.FUEL
                    every { odometer } returns 1050.also { lastFullAt = it }
                    every { amount } returns 100.0
                    every { isFullTank } returns true
                },
            ), 90.0, lastFullAt + 10
        )

        assertThat(estimate?.litersFromFull).isEqualTo(20.0)
        assertThat(estimate?.accuracy).isGreaterThan(0.5)
        assertThat(estimate?.accuracy).isNotEqualTo(1.0)
    }

    @Test
    fun estimateAtFullGivesFullAccuracy() {
        val estimate = TankEstimator.estimate(entriesGivingTwoLitersPerUnit, 90.0, lastFullAt)

        assertThat(estimate?.litersFromFull).isEqualTo(0.0)
        assertThat(estimate?.accuracy).isEqualTo(1.0)
    }

    @Test
    fun consumptionIsAveragedOverRecentFullTanks() {
        val entries = listOf(
            fuel(odo = 0, amount = null, full = true),
            fuel(odo = 500, amount = 1000.0, full = true), // Utenfor de siste fem strekningene
            fuel(odo = 1000, amount = 40.0, full = true),
            fuel(odo = 1500, amount = 40.0, full = true),
            fuel(odo = 2000, amount = 40.0, full = true),
            fuel(odo = 2500, amount = 60.0, full = true),
            fuel(odo = 3000, amount = 20.0, full = true),
        )
        val estimate = TankEstimator.estimate(entries, 60.0, 3100)

        // 200 liter over 2500 km
        assertThat(estimate?.litersFromFull).isEqualTo(8.0, offset(0.001))
    }

    @Test
    fun steadyConsumption_givesLowUncertainty() {
        val estimate = TankEstimator.estimate(steadyEntries(), 60.0, 2500)

        // Minste usikkerhet, 5 % av 40 liter
        assertThat(estimate?.uncertaintyLiters).isEqualTo(2.0, offset(0.001))
        assertThat(estimate?.accuracy).isGreaterThan(0.95)
    }

    @Test
    fun varyingConsumption_givesHigherUncertaintyThanSteady() {
        val varying = listOf(
            fuel(odo = 0, amount = null, full = true),
            fuel(odo = 500, amount = 30.0, full = true),
            fuel(odo = 1000, amount = 50.0, full = true),
            fuel(odo = 1500, amount = 30.0, full = true),
            fuel(odo = 2000, amount = 50.0, full = true),
        )
        val steadyUncertainty = TankEstimator.estimate(steadyEntries(), 60.0, 2500)!!.uncertaintyLiters
        val varyingUncertainty = TankEstimator.estimate(varying, 60.0, 2500)!!.uncertaintyLiters

        // Forbruket varierer 25 % rundt snittet
        assertThat(varyingUncertainty).isEqualTo(10.0, offset(0.001))
        assertThat(varyingUncertainty).isGreaterThan(steadyUncertainty)
    }

    @Test
    fun consumptionFromShortDistance_givesHighUncertainty() {
        val entries = listOf(
            fuel(odo = 1000, amount = null, full = true),
            fuel(odo = 1050, amount = 4.0, full = true),
        )
        val estimate = TankEstimator.estimate(entries, 60.0, 1150)

        // En full tank kan variere med 2 liter, som er halve mengden forbruket er målt fra
        assertThat(estimate?.uncertaintyLiters).isEqualTo(4.0, offset(0.001))
    }

    @Test
    fun estimateThatHadToBeCutAtEmptyTank_addsCutAmountToUncertainty() {
        val entries = listOf(
            fuel(odo = 1000, amount = null, full = true),
            fuel(odo = 2000, amount = 100.0, full = true),
            fuel(odo = 3600, amount = 120.0, full = false),
        )
        val estimate = TankEstimator.estimate(entries, 150.0, 3600)

        // 15 % av 160 liter brukt, pluss 10 liter som gikk under tom tank
        assertThat(estimate?.uncertaintyLiters).isEqualTo(34.0, offset(0.001))
    }

    @Test
    fun filledMoreThanEstimatedRoom_addsExcessToUncertainty() {
        val entries = listOf(
            fuel(odo = 1000, amount = null, full = true),
            fuel(odo = 1100, amount = 20.0, full = true),
            fuel(odo = 1200, amount = 35.0, full = false),
        )
        val estimate = TankEstimator.estimate(entries, 60.0, 1200)

        // 15 % av 20 liter brukt, pluss 15 liter mer fylt enn det var plass til
        assertThat(estimate?.uncertaintyLiters).isEqualTo(18.0, offset(0.001))
    }

    private fun steadyEntries() = listOf(
        fuel(odo = 0, amount = null, full = true),
        fuel(odo = 500, amount = 40.0, full = true),
        fuel(odo = 1000, amount = 40.0, full = true),
        fuel(odo = 1500, amount = 40.0, full = true),
        fuel(odo = 2000, amount = 40.0, full = true),
    )

    private fun fuel(odo: Int, amount: Double?, full: Boolean) = bookEntryWhere {
        every { type } returns EntryType.FUEL
        every { odometer } returns odo
        every { this@bookEntryWhere.amount } returns amount
        every { isFullTank } returns full
    }

    @Test
    fun filledMoreThanEstimatedLeft_cutsDownFullTankEstimate() {
        val entries = listOf(
            bookEntryWhere {
                every { type } returns EntryType.FUEL
                every { odometer } returns 1000
                every { isFullTank } returns true
            },
            bookEntryWhere {
                every { type } returns EntryType.FUEL
                every { odometer } returns 1100.also { lastFullAt = it }
                every { amount } returns 100.0
                every { isFullTank } returns true
            },
            bookEntryWhere {
                every { type } returns EntryType.FUEL
                every { odometer } returns 1200
                every { amount } returns 120.0
                every { isFullTank } returns false
            },
        )
        val estimateAtLastFueling = TankEstimator.estimate(entries, 150.0, 1200)
        assertThat(estimateAtLastFueling?.litersFromFull).isEqualTo(0.0)
        val estimateAtSomewhereAfterLastFueling = TankEstimator.estimate(entries, 150.0, 1300)
        assertThat(estimateAtSomewhereAfterLastFueling?.litersFromFull).isEqualTo(100.0)
    }

    @Test
    fun estimatedUsedMoreThanTank_calculatesFromEmptyTank() {
        val entries = listOf(
            bookEntryWhere {
                every { type } returns EntryType.FUEL
                every { odometer } returns 1000
                every { isFullTank } returns true
            },
            bookEntryWhere {
                every { type } returns EntryType.FUEL
                every { odometer } returns 2000.also { lastFullAt = it }
                every { amount } returns 100.0
                every { isFullTank } returns true
            },
            bookEntryWhere {
                every { type } returns EntryType.FUEL
                every { odometer } returns 3600
                every { amount } returns 120.0
                every { isFullTank } returns false
            },
        )
        val estimateAtLastFueling = TankEstimator.estimate(entries, 150.0, 3600)
        assertThat(estimateAtLastFueling?.litersFromFull).isEqualTo(30.0)
        val estimateAtSomewhereAfterLastFueling = TankEstimator.estimate(entries, 150.0, 3700)
        assertThat(estimateAtSomewhereAfterLastFueling?.litersFromFull).isEqualTo(40.0)
    }

    @Test
    fun neverFullGivesNull() {
        assertThat(
            TankEstimator.estimate(
                listOf(
                    bookEntryWhere {
                        every { type } returns EntryType.FUEL
                        every { odometer } returns 1000
                        every { isFullTank } returns false
                    },
                    bookEntryWhere {
                        every { type } returns EntryType.FUEL
                        every { odometer } returns 1050
                        every { amount } returns 100.0
                        every { isFullTank } returns false
                    },
                ), 90.0, 1100
            )
        )
            .isNull()
    }
}

private fun bookEntryWhere(stuff: BookEntry.() -> Unit): BookEntry {
    return mockk<BookEntry>(relaxed = true).apply {
        stuff()
        every { compareTo(any()) } answers { callOriginal() }
    }
}
