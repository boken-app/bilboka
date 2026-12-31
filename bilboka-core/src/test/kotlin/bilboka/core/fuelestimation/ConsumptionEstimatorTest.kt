package bilboka.core.fuelestimation

import bilboka.core.book.domain.BookEntry
import bilboka.core.book.domain.EntryType
import bilboka.core.vehicle.domain.OdometerUnit
import io.mockk.every
import io.mockk.mockk
import org.assertj.core.api.Assertions.assertThat
import org.assertj.core.data.Offset.offset
import org.junit.jupiter.api.Nested
import org.junit.jupiter.api.Test
import java.time.LocalDate
import java.time.LocalTime.NOON

class ConsumptionEstimatorTest {

    @Nested
    inner class LastEstimate {

        @Test
        fun noEstimateWhenNoAmounts() {
            assertThat(
                ConsumptionEstimator(
                    listOf(
                        bookEntryWhere {
                            every { type } returns EntryType.MAINTENANCE
                        },
                        bookEntryWhere {
                            every { type } returns EntryType.FUEL
                            every { odometer } returns 1200
                        },
                        bookEntryWhere {
                            every { type } returns EntryType.FUEL
                            every { odometer } returns 1400
                        },
                        bookEntryWhere {
                            every { type } returns EntryType.BASIC
                        },
                    )
                ).lastEstimate()
            ).isNull()
        }

        @Test
        fun canNotEstimateFromSingleEntry() {
            assertThat(
                ConsumptionEstimator(
                    listOf(
                        bookEntryWhere {
                            every { type } returns EntryType.BASIC
                        },
                        bookEntryWhere {
                            every { type } returns EntryType.FUEL
                            every { odometer } returns 1200
                            every { amount } returns 200.0
                            every { isFullTank } returns true
                        },
                        bookEntryWhere {
                            every { type } returns EntryType.BASIC
                        },
                    )
                ).lastEstimate()
            ).isNull()
        }

        @Test
        fun lastEstimateFromTwoFuelEntries() {
            assertThat(
                ConsumptionEstimator(
                    listOf(
                        bookEntryWhere {
                            every { type } returns EntryType.FUEL
                            every { odometer } returns 1000
                            every { isFullTank } returns true
                        },
                        bookEntryWhere {
                            every { type } returns EntryType.FUEL
                            every { odometer } returns 1100
                            every { amount } returns 100.0
                            every { isFullTank } returns true
                        },
                    )
                ).lastEstimate()?.amountPerDistance()
            ).isEqualTo(1.0)
        }

        @Test
        fun lastEstimateFromSeveralFuelEntries() {
            assertThat(
                ConsumptionEstimator(
                    listOf(
                        bookEntryWhere {
                            every { type } returns EntryType.FUEL
                            every { odometer } returns 1000
                            every { amount } returns 50.0
                            every { isFullTank } returns true
                        },
                        bookEntryWhere {
                            every { type } returns EntryType.FUEL
                            every { odometer } returns 1100
                            every { amount } returns 90.0
                            every { isFullTank } returns true
                        },
                        bookEntryWhere {
                            every { type } returns EntryType.FUEL
                            every { odometer } returns 1200
                            every { amount } returns 200.0
                            every { isFullTank } returns true
                        },
                    )
                ).lastEstimate()?.amountPerDistance()
            ).isEqualTo(2.0)
        }

        @Test
        fun lastEstimateFromSeveralEntries() {
            assertThat(
                ConsumptionEstimator(
                    listOf(
                        bookEntryWhere {
                            every { type } returns EntryType.FUEL
                            every { odometer } returns 1000
                            every { isFullTank } returns true
                        },
                        bookEntryWhere {
                            every { type } returns EntryType.FUEL
                            every { odometer } returns 1100
                            every { amount } returns 90.0
                            every { isFullTank } returns true
                        },
                        bookEntryWhere {
                            every { type } returns EntryType.MAINTENANCE
                            every { odometer } returns 1100
                        },
                        bookEntryWhere {
                            every { type } returns EntryType.FUEL
                            every { odometer } returns 1200
                            every { amount } returns 200.0
                            every { isFullTank } returns true
                        },
                    )
                ).lastEstimate()?.amountPerDistance()
            ).isEqualTo(2.0)
        }

        @Test
        fun lastEstimateFromSeveralFuelEntriesWithSomeNotFull() {
            assertThat(
                ConsumptionEstimator(
                    listOf(
                        bookEntryWhere {
                            every { type } returns EntryType.FUEL
                            every { odometer } returns 1000
                            every { isFullTank } returns true
                        },
                        bookEntryWhere {
                            every { type } returns EntryType.FUEL
                            every { odometer } returns 1100
                            every { amount } returns 80.0
                        },
                        bookEntryWhere {
                            every { type } returns EntryType.FUEL
                            every { odometer } returns 1150
                            every { amount } returns 30.0
                        },
                        bookEntryWhere {
                            every { type } returns EntryType.FUEL
                            every { odometer } returns 1200
                            every { amount } returns 90.0
                            every { isFullTank } returns true
                        },
                    )
                ).lastEstimate()?.amountPerDistance()
            ).isEqualTo(1.0)
        }

        @Test
        fun amountOnOtherEntryTypes_isNotFuel() {
            assertThat(
                ConsumptionEstimator(
                    listOf(
                        bookEntryWhere {
                            every { type } returns EntryType.FUEL
                            every { odometer } returns 1000
                            every { isFullTank } returns true
                        },
                        bookEntryWhere {
                            every { type } returns EntryType.MAINTENANCE
                            every { odometer } returns 1050
                            every { amount } returns 4.0
                        },
                        bookEntryWhere {
                            every { type } returns EntryType.FUEL
                            every { odometer } returns 1100
                            every { amount } returns 100.0
                            every { isFullTank } returns true
                        },
                    )
                ).lastEstimate()?.amountEstimate
            ).isEqualTo(100.0)
        }

        @Test
        fun lastEstimateWhenLastFullEntryDidNotHaveAmount() {
            assertThat(
                ConsumptionEstimator(
                    listOf(
                        bookEntryWhere {
                            every { type } returns EntryType.FUEL
                            every { odometer } returns 1000
                            every { amount } returns 50.0
                            every { isFullTank } returns true
                        },
                        bookEntryWhere {
                            every { type } returns EntryType.FUEL
                            every { odometer } returns 1100
                            every { amount } returns 200.0
                        },
                        bookEntryWhere {
                            every { type } returns EntryType.FUEL
                            every { odometer } returns 1200
                            every { amount } returns 100.0
                        },
                        bookEntryWhere {
                            every { odometer } returns 1200
                            every { isFullTank } returns true
                        },
                    )
                ).lastEstimate()?.amountPerDistance()
            ).isEqualTo(1.5)
        }

        @Test
        fun lastEstimateWhenTwoEntriesHasSameOdo() {
            assertThat(
                ConsumptionEstimator(
                    listOf(
                        bookEntryWhere {
                            every { type } returns EntryType.FUEL
                            every { odometer } returns 1000
                            every { amount } returns 50.0
                            every { isFullTank } returns true
                        },
                        bookEntryWhere {
                            every { type } returns EntryType.FUEL
                            every { odometer } returns 1100
                            every { amount } returns 20.0
                        },
                        bookEntryWhere {
                            every { type } returns EntryType.FUEL
                            every { odometer } returns 1100
                            every { amount } returns 80.0
                            every { isFullTank } returns true
                        },
                    )
                ).lastEstimate()?.amountPerDistance()
            ).isEqualTo(1.0)
        }
    }

    @Nested
    inner class EstimateAtOdo {
        val entries = listOf(
            bookEntryWhere {
                every { type } returns EntryType.FUEL
                every { odometer } returns 1000
                every { isFullTank } returns true
            },
            bookEntryWhere {
                every { type } returns EntryType.FUEL
                every { odometer } returns 1100
                every { amount } returns 90.0
                every { isFullTank } returns true
            },
            bookEntryWhere {
                every { type } returns EntryType.MAINTENANCE
                every { odometer } returns 1100
            },
            bookEntryWhere {
                every { type } returns EntryType.FUEL
                every { odometer } returns 1200
                every { amount } returns 200.0
                every { isFullTank } returns true
            },
        )

        @Test
        fun estimateAtLastOne() {
            assertThat(
                ConsumptionEstimator(entries).estimateAt(
                    1200
                )?.amountPerDistance()
            ).isEqualTo(2.0)
        }

        @Test
        fun estimateBeforeLastOne_isSameAsLastOne() {
            assertThat(
                ConsumptionEstimator(entries).estimateAt(
                    1150
                )?.amountPerDistance()
            ).isEqualTo(2.0)
        }

        @Test
        fun estimateAtMiddleOne_isOtherEstimate() {
            assertThat(
                ConsumptionEstimator(entries).estimateAt(
                    1100
                )?.amountPerDistance()
            ).isEqualTo(0.9)
        }

        @Test
        fun estimateBeforeMiddleOne_isSameAsMiddleOne() {
            assertThat(
                ConsumptionEstimator(entries).estimateAt(
                    1001
                )?.amountPerDistance()
            ).isEqualTo(0.9)
        }

        @Test
        fun estimateAfterLastOne_isSameAsLast() {
            assertThat(
                ConsumptionEstimator(entries).estimateAt(
                    1250
                )?.amountPerDistance()
            ).isEqualTo(2.0)
        }

        @Test
        fun estimateBeforeFirstOne_isUnknown() {
            assertThat(
                ConsumptionEstimator(entries).estimateAt(
                    900
                )?.amountPerDistance()
            ).isNull()
        }
    }

    @Nested
    inner class EstimateAtTime {
        val entries = listOf(
            bookEntryWhere {
                every { type } returns EntryType.FUEL
                every { dateTime } returns LocalDate.of(2020, 1, 1).atTime(NOON)
                every { odometer } returns 1000
                every { isFullTank } returns true
            },
            bookEntryWhere {
                every { type } returns EntryType.FUEL
                every { dateTime } returns LocalDate.of(2020, 2, 1).atTime(NOON)
                every { odometer } returns 1100
                every { amount } returns 90.0
                every { isFullTank } returns true
            },
            bookEntryWhere {
                every { type } returns EntryType.MAINTENANCE
                every { dateTime } returns LocalDate.of(2020, 2, 10).atTime(NOON)
                every { odometer } returns 1100
            },
            bookEntryWhere {
                every { type } returns EntryType.FUEL
                every { dateTime } returns LocalDate.of(2020, 3, 10).atTime(NOON)
                every { odometer } returns 1200
                every { amount } returns 200.0
                every { isFullTank } returns true
            },
        )

        @Test
        fun estimateAtLastOne() {
            assertThat(
                ConsumptionEstimator(entries).estimateAt(
                    LocalDate.of(2020, 3, 10).atTime(NOON)
                )?.amountPerDistance()
            ).isEqualTo(2.0)
        }

        @Test
        fun estimateBeforeLastOne_isSameAsLastOne() {
            assertThat(
                ConsumptionEstimator(entries).estimateAt(
                    LocalDate.of(2020, 2, 2).atTime(NOON)
                )?.amountPerDistance()
            ).isEqualTo(2.0)
        }

        @Test
        fun estimateAtMiddleOne_isOtherEstimate() {
            assertThat(
                ConsumptionEstimator(entries).estimateAt(
                    LocalDate.of(2020, 2, 1).atTime(NOON)
                )?.amountPerDistance()
            ).isEqualTo(0.9)
        }

        @Test
        fun estimateBeforeMiddleOne_isSameAsMiddleOne() {
            assertThat(
                ConsumptionEstimator(entries).estimateAt(
                    LocalDate.of(2020, 1, 15).atTime(NOON)
                )?.amountPerDistance()
            ).isEqualTo(0.9)
        }

        @Test
        fun estimateAfterLastOne_isSameAsLast() {
            assertThat(
                ConsumptionEstimator(entries).estimateAt(
                    LocalDate.of(2020, 5, 1).atTime(NOON)
                )?.amountPerDistance()
            ).isEqualTo(2.0)
        }

        @Test
        fun estimateBeforeFirstOne_isUnknown() {
            assertThat(
                ConsumptionEstimator(entries).estimateAt(
                    LocalDate.of(2019, 2, 1).atTime(NOON)
                )?.amountPerDistance()
            ).isNull()
        }
    }

    @Nested
    inner class EstimateBetween {
        val entries = listOf(
            bookEntryWhere {
                every { type } returns EntryType.FUEL
                every { dateTime } returns LocalDate.of(2020, 1, 1).atTime(NOON)
                every { odometer } returns 1000
                every { isFullTank } returns true
            },
            bookEntryWhere {
                every { type } returns EntryType.FUEL
                every { dateTime } returns LocalDate.of(2020, 2, 1).atTime(NOON)
                every { odometer } returns 1100
                every { amount } returns 90.0
                every { costNOK } returns 150.0
                every { isFullTank } returns true
            },
            bookEntryWhere {
                every { type } returns EntryType.MAINTENANCE
                every { dateTime } returns LocalDate.of(2020, 2, 10).atTime(NOON)
                every { odometer } returns 1100
            },
            bookEntryWhere {
                every { type } returns EntryType.FUEL
                every { dateTime } returns LocalDate.of(2020, 3, 10).atTime(NOON)
                every { odometer } returns 1200
                every { amount } returns 200.0
                every { costNOK } returns 600.0
                every { isFullTank } returns true
            },
            bookEntryWhere {
                every { type } returns EntryType.EVENT
                every { dateTime } returns LocalDate.of(2020, 3, 20).atTime(NOON)
                every { odometer } returns 1300
            },
        )

        @Nested
        inner class SpotEstimates {

            @Test
            fun estimateAtCloseToLast() {
                assertThat(
                    ConsumptionEstimator(entries).closestSpotEstimateBetween(
                        1110,
                        1200
                    )?.amountPerDistance()
                ).isEqualTo(2.0)
            }

            @Test
            fun estimateAll() {
                val estimate = ConsumptionEstimator(entries).closestSpotEstimateBetween(
                    1000,
                    1200
                )
                assertThat(estimate?.amountEstimate).isEqualTo(290.0)
                assertThat(estimate?.costEstimate).isEqualTo(750.0)
                assertThat(estimate?.amountPerDistance()).isEqualTo(1.45)
            }

            @Test
            fun estimateFirst() {
                val estimate = ConsumptionEstimator(entries).closestSpotEstimateBetween(
                    1000,
                    1100
                )
                assertThat(estimate?.amountEstimate).isEqualTo(90.0)
                assertThat(estimate?.costEstimate).isEqualTo(150.0)
                assertThat(estimate?.amountPerDistance()).isEqualTo(0.9)
            }

            @Test
            fun estimateAtCloseToLastTime() {
                assertThat(
                    ConsumptionEstimator(entries).closestSpotEstimateBetween(
                        LocalDate.of(2020, 2, 10).atTime(NOON),
                        LocalDate.of(2020, 3, 10).atTime(NOON)
                    )?.amountPerDistance()
                ).isEqualTo(2.0)
            }

            @Test
            fun estimateAllTimes() {
                assertThat(
                    ConsumptionEstimator(entries).closestSpotEstimateBetween(
                        LocalDate.of(2020, 1, 1).atTime(NOON),
                        LocalDate.of(2020, 3, 10).atTime(NOON)
                    )?.amountPerDistance()
                ).isEqualTo(1.45)
            }

            @Test
            fun estimateFirstTime() {
                assertThat(
                    ConsumptionEstimator(entries).closestSpotEstimateBetween(
                        LocalDate.of(2020, 1, 1).atTime(NOON),
                        LocalDate.of(2020, 2, 1).atTime(NOON)
                    )?.amountPerDistance()
                ).isEqualTo(0.9)
            }

            @Test
            fun estimateAtOtherEventAfterLastFuel_staysLikeLast() {
                assertThat(
                    ConsumptionEstimator(entries).closestSpotEstimateBetween(
                        LocalDate.of(2020, 2, 10).atTime(NOON),
                        LocalDate.of(2020, 3, 20).atTime(NOON)
                    )?.amountPerDistance()
                ).isEqualTo(2.0)
            }
        }

        @Nested
        inner class EstiamteRange {
            @Test
            fun rangeOfAll_shouldHaveTwoEstimates() {
                val estimateRange = ConsumptionEstimator(entries).estimateRange(
                    0,
                    2000
                )
                assertThat(estimateRange).hasSize(2)
                assertThat(estimateRange.first().amountPerDistance()).isEqualTo(0.9)
                assertThat(estimateRange.last().amountPerDistance()).isEqualTo(2.0)
            }

            @Test
            fun afterRange_shouldUseLastEstimate() {
                val consumptionEstimator = ConsumptionEstimator(entries)

                val estimateRange = consumptionEstimator.estimateRange(
                    2000,
                    3000
                )
                assertThat(estimateRange).hasSize(1)
                assertThat(estimateRange.first().amountPerDistance()).isEqualTo(2.0)
            }

            @Test
            fun beforeRange_shouldUseFirstEstimate() {
                val estimateRange = ConsumptionEstimator(entries).estimateRange(
                    0,
                    100
                )
                assertThat(estimateRange).hasSize(1)
                assertThat(estimateRange.first().amountPerDistance()).isEqualTo(0.9)
            }
        }

        @Nested
        inner class ContinousEstimates {
            @Test
            fun estimateFirst_sameResultWhenContinous() {
                val estimate = ConsumptionEstimator(entries).continousEstimateBetween(
                    1000,
                    1100
                )
                assertThat(estimate?.amountEstimate).isEqualTo(90.0)
                assertThat(estimate?.costEstimate).isEqualTo(150.0)
                assertThat(estimate?.amountPerDistance()).isEqualTo(0.9)
                assertThat(estimate?.costPerDistance()).isEqualTo(1.5)
            }

            @Test
            fun estimateHalfOfFirst_halfAmountButSameConsumption() {
                val estimate = ConsumptionEstimator(entries).continousEstimateBetween(
                    1000,
                    1050
                )
                assertThat(estimate?.amountEstimate).isEqualTo(45.0)
                assertThat(estimate?.costEstimate).isEqualTo(75.0)
                assertThat(estimate?.amountPerDistance()).isEqualTo(0.9)
                assertThat(estimate?.costPerDistance()).isEqualTo(1.5)
            }

            @Test
            fun estimateUntilHalfOfLast() {
                val estimate = ConsumptionEstimator(entries).continousEstimateBetween(
                    1000,
                    1150
                )
                assertThat(estimate?.amountEstimate).isEqualTo(190.0)
            }

            @Test
            fun estimateAll_sameResultWhenContinous() {
                val estimate = ConsumptionEstimator(entries).continousEstimateBetween(
                    1000,
                    1200
                )
                assertThat(estimate?.amountEstimate).isEqualTo(290.0)
                assertThat(estimate?.costEstimate).isEqualTo(750.0)
                assertThat(estimate?.amountPerDistance()).isEqualTo(1.45)
            }

            @Test
            fun estimateFirstTwiceAsLong_usesFirstEstimateDoubled() {
                val estimate = ConsumptionEstimator(entries).continousEstimateBetween(
                    900,
                    1100
                )
                assertThat(estimate?.amountEstimate).isEqualTo(180.0)
                assertThat(estimate?.amountPerDistance()).isEqualTo(0.9)
            }

            @Test
            fun estimateLastTwiceAsLong_usesLastEstimateDoubled() {
                val estimate = ConsumptionEstimator(entries).continousEstimateBetween(
                    1100,
                    1300
                )
                assertThat(estimate?.amountEstimate).isEqualTo(400.0)
                assertThat(estimate?.amountPerDistance()).isEqualTo(2.0)
            }

            @Test
            fun estimateOutsideOfLast_usesLastEstimate() {
                val estimate = ConsumptionEstimator(entries).continousEstimateBetween(
                    1300,
                    1400
                )
                assertThat(estimate?.amountEstimate).isEqualTo(200.0)
                assertThat(estimate?.amountPerDistance()).isEqualTo(2.0)
            }

            @Test
            fun estimateBeforeFirstFullTank_usesFirstEstimate() {
                val estimate = ConsumptionEstimator(entries).continousEstimateBetween(
                    900,
                    950
                )
                assertThat(estimate?.amountEstimate).isEqualTo(45.0, offset(0.001))
                assertThat(estimate?.isExtrapolated).isTrue()
            }

            @Test
            fun partialFillsBetweenFullTanks_areIncluded() {
                val estimate = ConsumptionEstimator(
                    listOf(
                        bookEntryWhere {
                            every { type } returns EntryType.FUEL
                            every { dateTime } returns LocalDate.of(2020, 1, 1).atTime(NOON)
                            every { odometer } returns 1000
                            every { isFullTank } returns true
                        },
                        bookEntryWhere {
                            every { type } returns EntryType.FUEL
                            every { dateTime } returns LocalDate.of(2020, 1, 10).atTime(NOON)
                            every { odometer } returns 1050
                            every { amount } returns 30.0
                            every { costNOK } returns 600.0
                            every { isFullTank } returns false
                        },
                        bookEntryWhere {
                            every { type } returns EntryType.FUEL
                            every { dateTime } returns LocalDate.of(2020, 2, 1).atTime(NOON)
                            every { odometer } returns 1100
                            every { amount } returns 20.0
                            every { costNOK } returns 400.0
                            every { isFullTank } returns true
                        },
                    )
                ).continousEstimateBetween(1000, 1100)

                assertThat(estimate?.amountEstimate).isEqualTo(50.0)
                assertThat(estimate?.costEstimate).isEqualTo(1000.0)
            }

            @Test
            fun canNotEstimate_returnsNull() {
                val estimate = ConsumptionEstimator(
                    listOf(
                        bookEntryWhere {
                            every { type } returns EntryType.FUEL
                            every { dateTime } returns LocalDate.of(2020, 1, 1).atTime(NOON)
                            every { odometer } returns 1000
                            every { isFullTank } returns true
                        },
                        bookEntryWhere {
                            every { type } returns EntryType.MAINTENANCE
                            every { dateTime } returns LocalDate.of(2020, 2, 10).atTime(NOON)
                            every { odometer } returns 1100
                        })
                ).continousEstimateBetween(
                    1100,
                    1300
                )
                assertThat(estimate).isNull()
            }

            @Test
            fun noEntries_returnsNull() {
                val estimate = ConsumptionEstimator(
                    listOf()
                ).continousEstimateBetween(
                    1100,
                    1300
                )
                assertThat(estimate).isNull()
            }
        }
    }

    @Nested
    inner class Costs {

        private fun fullTank(odo: Int, amount: Double?, cost: Double?) = bookEntryWhere {
            every { type } returns EntryType.FUEL
            every { dateTime } returns LocalDate.of(2020, 1, 1).plusDays(odo.toLong()).atTime(NOON)
            every { odometer } returns odo
            every { this@bookEntryWhere.amount } returns amount
            every { costNOK } returns cost
            every { isFullTank } returns true
        }

        private fun partialTank(odo: Int, amount: Double, cost: Double?) = bookEntryWhere {
            every { type } returns EntryType.FUEL
            every { dateTime } returns LocalDate.of(2020, 1, 1).plusDays(odo.toLong()).atTime(NOON)
            every { odometer } returns odo
            every { this@bookEntryWhere.amount } returns amount
            every { costNOK } returns cost
            every { isFullTank } returns false
        }

        @Test
        fun noPrices_givesUnknownCost() {
            val estimate = ConsumptionEstimator(
                listOf(fullTank(1000, null, null), fullTank(1100, 10.0, null))
            ).lastEstimate()

            assertThat(estimate?.amountEstimate).isEqualTo(10.0)
            assertThat(estimate?.costEstimate).isNull()
            assertThat(estimate?.costPerDistance()).isNull()
        }

        @Test
        fun somePricesMissing_usesAveragePrice() {
            val estimate = ConsumptionEstimator(
                listOf(
                    fullTank(1000, null, null),
                    partialTank(1050, 10.0, 200.0),
                    partialTank(1070, 10.0, null),
                    fullTank(1100, 20.0, 600.0)
                )
            ).lastEstimate()

            // 800 kr for 30 liter, så de 10 literne uten pris koster 266,67 kr
            assertThat(estimate?.amountEstimate).isEqualTo(40.0)
            assertThat(estimate?.costEstimate).isEqualTo(1066.67, offset(0.01))
        }

        @Test
        fun continous_noPrices_givesUnknownCost() {
            val estimate = ConsumptionEstimator(
                listOf(fullTank(1000, null, null), fullTank(1100, 10.0, null), fullTank(1200, 20.0, null))
            ).continousEstimateBetween(1000, 1250)

            assertThat(estimate?.amountEstimate).isEqualTo(40.0)
            assertThat(estimate?.costEstimate).isNull()
        }

        @Test
        fun continous_estimateWithoutPrice_usesAveragePriceFromOthers() {
            val estimate = ConsumptionEstimator(
                listOf(fullTank(1000, null, null), fullTank(1100, 10.0, 200.0), fullTank(1200, 20.0, null))
            ).continousEstimateBetween(1000, 1250)

            // 20 kr/l, også for de 20 literne uten pris og de 10 som er ekstrapolert
            assertThat(estimate?.amountEstimate).isEqualTo(40.0)
            assertThat(estimate?.costEstimate).isEqualTo(800.0, offset(0.001))
        }
    }

    @Nested
    inner class FullTanksAtSameOdometer {
        val entries = listOf(
            bookEntryWhere {
                every { type } returns EntryType.FUEL
                every { dateTime } returns LocalDate.of(2020, 1, 1).atTime(NOON)
                every { odometer } returns 1000
                every { isFullTank } returns true
            },
            bookEntryWhere {
                every { type } returns EntryType.FUEL
                every { dateTime } returns LocalDate.of(2020, 2, 1).atTime(NOON)
                every { odometer } returns 1100
                every { amount } returns 8.0
                every { isFullTank } returns true
            },
            bookEntryWhere {
                every { type } returns EntryType.FUEL
                every { dateTime } returns LocalDate.of(2020, 2, 1).atTime(NOON.plusMinutes(5))
                every { odometer } returns 1100
                every { amount } returns 2.0
                every { isFullTank } returns true
            },
        )

        @Test
        fun lastEstimate_countsEarlierAsPartialFill() {
            val estimate = ConsumptionEstimator(entries).lastEstimate()

            assertThat(estimate?.amountEstimate).isEqualTo(10.0)
            assertThat(estimate?.amountPerDistance()).isEqualTo(0.1)
        }

        @Test
        fun continousEstimate_isFinite() {
            assertThat(ConsumptionEstimator(entries).continousEstimateBetween(1050, 1150)?.amountEstimate)
                .isEqualTo(10.0, offset(0.001))
        }
    }

    @Nested
    inner class Extrapolation {
        val entries = listOf(
            bookEntryWhere {
                every { type } returns EntryType.FUEL
                every { odometer } returns 1000
                every { isFullTank } returns true
            },
            bookEntryWhere {
                every { type } returns EntryType.FUEL
                every { odometer } returns 1100
                every { amount } returns 10.0
                every { isFullTank } returns true
            },
        )

        @Test
        fun betweenFillings_isMeasured() {
            assertThat(ConsumptionEstimator(entries).continousEstimateBetween(1020, 1080)?.isExtrapolated)
                .isFalse()
        }

        @Test
        fun afterLastFilling_isExtrapolated() {
            assertThat(ConsumptionEstimator(entries).continousEstimateBetween(1050, 1150)?.isExtrapolated)
                .isTrue()
        }

        @Test
        fun beforeFirstFilling_isExtrapolated() {
            assertThat(ConsumptionEstimator(entries).continousEstimateBetween(950, 1050)?.isExtrapolated)
                .isTrue()
        }

        @Test
        fun spotEstimate_isMeasured() {
            assertThat(ConsumptionEstimator(entries).lastEstimate()?.isExtrapolated).isFalse()
        }
    }

    @Nested
    inner class Units {

        @Test
        fun missingOdometerUnit_givesUnknownLitersPer10Km() {
            assertThat(
                ConsumptionPointEstimationResult(
                    amountEstimate = 1.0,
                    estimatedAt = bookEntryWhere { every { odometer } returns 10 },
                    estimatedFrom = bookEntryWhere { every { odometer } returns 9 },
                    odometerUnit = null
                ).litersPer10Km()
            ).isNull()
        }

        @Test
        fun noDistance_givesUnknownLitersPer10Km() {
            assertThat(
                ContinousEstimationResult(
                    odoStart = 10,
                    odoEnd = 10,
                    amountEstimate = 1.0,
                    odometerUnit = OdometerUnit.KILOMETERS
                ).litersPer10Km()
            ).isNull()
        }

        @Test
        fun litersPer10KmCalculatedFromKilometers() {
            assertThat(
                ConsumptionPointEstimationResult(
                    amountEstimate = 1.0,
                    estimatedAt = bookEntryWhere { every { odometer } returns 10 },
                    estimatedFrom = bookEntryWhere { every { odometer } returns 9 },
                    odometerUnit = OdometerUnit.KILOMETERS
                ).litersPer10Km()
            ).isEqualTo(10.0)
        }

        @Test
        fun litersPer10KmCalculatedFromMiles() {
            assertThat(
                ConsumptionPointEstimationResult(
                    amountEstimate = 1.0,
                    estimatedAt = bookEntryWhere { every { odometer } returns 10 },
                    estimatedFrom = bookEntryWhere { every { odometer } returns 9 },
                    odometerUnit = OdometerUnit.MILES
                ).litersPer10Km()
            ).isEqualTo(6.21, offset(0.1))
        }
    }

}

private fun bookEntryWhere(stuff: BookEntry.() -> Unit): BookEntry {
    return mockk<BookEntry>(relaxed = true).apply {
        stuff()
        every { compareTo(any()) } answers { callOriginal() }
    }
}
