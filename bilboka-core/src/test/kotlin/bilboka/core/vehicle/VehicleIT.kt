package bilboka.core.vehicle

import bilboka.core.H2Test
import bilboka.core.addTestEntry
import bilboka.core.book.domain.EntryType
import bilboka.core.vehicle.domain.FuelType
import bilboka.core.vehicle.domain.Vehicle
import org.assertj.core.api.Assertions.assertThat
import org.jetbrains.exposed.v1.jdbc.transactions.transaction
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Nested
import org.junit.jupiter.api.Test
import java.time.LocalDateTime

internal class VehicleIT : H2Test() {

    private lateinit var vehicle: Vehicle

    @BeforeEach
    fun setup() {
        vehicle = transaction {
            Vehicle.new {
                name = "testbilen"
                fuelType = FuelType.DIESEL
            }
        }
    }

    @Nested
    inner class GetLastEntry {
        @Test
        fun getsLastFuelEntryByTime() {
            vehicle.addTestEntry(odometer = 123590, dateTime = LocalDateTime.now().minusDays(2))
            val last = vehicle.addTestEntry(odometer = 123, dateTime = LocalDateTime.now().minusDays(1))

            transaction {
                assertThat(vehicle.lastEntry(EntryType.FUEL)?.id).isEqualTo(last.id)
            }
        }

        @Test
        fun handlesNull() {
            val onlyDated = vehicle.addTestEntry(odometer = 123, dateTime = LocalDateTime.now().minusDays(1))
            vehicle.addTestEntry(odometer = 123590, dateTime = null)

            transaction {
                assertThat(vehicle.lastEntry(EntryType.FUEL)?.id).isEqualTo(onlyDated.id)
            }
        }

        @Test
        fun getMaintenanceGetsLastByTimeOrOdometer() {
            fun maintenance(item: String, odometer: Int?, dateTime: LocalDateTime?) =
                vehicle.addTestEntry(EntryType.MAINTENANCE, odometer, dateTime, maintenanceItem = item)

            val lastBremsekloss = maintenance("BREMSEKLOSSER", 234888, null)
            maintenance("BREMSEKLOSSER", 234875, LocalDateTime.now().minusDays(2))
            val lastOlje = maintenance("OLJE", null, LocalDateTime.now().minusDays(1))
            maintenance("OLJE", 234877, LocalDateTime.now().minusDays(2))
            maintenance("OLJE", 234665, null)

            transaction {
                assertThat(vehicle.lastMaintenance("BREMSEKLOSSER")?.id).isEqualTo(lastBremsekloss.id)
                assertThat(vehicle.lastMaintenance("OLJE")?.id).isEqualTo(lastOlje.id)
            }
        }

        @Test
        fun maintenanceItemIsFoundByUnnormalizedName() {
            vehicle.addTestEntry(EntryType.MAINTENANCE, 2000, maintenanceItem = "OLJE_SKIFT")

            transaction {
                assertThat(vehicle.lastMaintenance("olje skift")?.odometer).isEqualTo(2000)
                assertThat(vehicle.lastMaintenance("Olje skift")?.odometer).isEqualTo(2000)
            }
        }
    }
}
