package bilboka.messagebot;

import bilboka.core.vehicle.domain.FuelType
import org.assertj.core.api.Assertions.assertThat
import org.jetbrains.exposed.v1.jdbc.transactions.transaction
import org.junit.jupiter.api.Test
import java.time.LocalDateTime

class MessageBotTripsIT : AbstractMessageBotIT() {

    @Test
    fun canStartAndEndTrip() {
        processMessagaAndAssertReply(
            message = "start tur xc70 45677",
            reply = { it.contains("Navn på turen?") },
        )
        processMessagaAndAssertReply(
            message = "Gøy tur",
            reply = { it.contains("Sjekk aktiv tur") },
            // reply = { it.contains("Tur 'Gøy tur' startet for xc 70 ved 45677") }, // TODO bedre mocking
        )
        processMessagaAndAssertReply(
            message = "aktiv tur xc70",
            reply = { it.contains("Gøy tur") },
        )
        processMessagaAndAssertReply(
            message = "avslutt tur xc70 45777",
            reply = { it.contains("Kjørt 100 km") },
        )
        messageBot.processMessage("tur-rapport xc70", validSender)
        assertThat(testMessenger.fileSent).isNotNull
    }

    @Test
    fun endTripWithoutFuelEntries_leavesOutCost() {
        vehicleService.addVehicle(name = "tørrbil", fuelType = FuelType.BENSIN)
        startTrip("tørrbil", 11000)

        processMessagaAndAssertReply(
            message = "avslutt tur tørrbil 11100",
            reply = "🏁 Avsluttet tur 'Gøy tur'. Kjørt 100 km og brukt ca. (ukjent) liter drivstoff ((ukjent) l/mil).",
        )
    }

    @Test
    fun canEndTripWhenVehicleHasNoOdometerUnit() {
        val vehicle = vehicleService.addVehicle(name = "enhetsløs", fuelType = FuelType.BENSIN)
        transaction { vehicle.odometerUnit = null }
        book.addFuel(vehicle, LocalDateTime.now().minusDays(2), 11000, 8.0, 160.0, isFull = true, source = "test")
        book.addFuel(vehicle, LocalDateTime.now().minusDays(1), 11100, 8.0, 160.0, isFull = true, source = "test")
        startTrip("enhetsløs", 11100)

        processMessagaAndAssertReply(
            message = "avslutt tur enhetsløs 11200",
            reply = "🏁 Avsluttet tur 'Gøy tur'. Kjørt 100 km og brukt ca. 8 liter drivstoff ((ukjent) l/mil). " +
                    "Beregnet kostnad: 160 kr. Tallene er delvis anslått ut fra fyllinger før eller etter turen.",
        )
        processMessagaAndAssertReply(
            message = "aktiv tur enhetsløs",
            reply = { it.contains("Ingen aktiv tur") },
        )
    }

    @Test
    fun odometerCanHaveUnit() {
        vehicleService.addVehicle(name = "kmbil", fuelType = FuelType.BENSIN)
        processMessagaAndAssertReply("start tur kmbil 900 km", reply = { it.contains("Navn på turen?") })
        processMessagaAndAssertReply("Gøy tur", reply = { it.contains("Sjekk aktiv tur") })
        processMessagaAndAssertReply("avslutt tur kmbil 1000km", reply = { it.contains("Kjørt 100 km") })
    }

    @Test
    fun odometerCanHaveUnitWhenAskedFor() {
        vehicleService.addVehicle(name = "spurtbil", fuelType = FuelType.BENSIN)
        processMessagaAndAssertReply("start tur spurtbil", reply = { it.contains("Kilometerstand?") })
        processMessagaAndAssertReply("45677 km", reply = { it.contains("Navn på turen?") })
        processMessagaAndAssertReply("Gøy tur", reply = { it.contains("Sjekk aktiv tur") })
        processMessagaAndAssertReply("avslutt tur spurtbil", reply = { it.contains("Kilometerstand?") })
        processMessagaAndAssertReply("45777 KM", reply = { it.contains("Kjørt 100 km") })
    }

    private fun startTrip(vehicleName: String, odometer: Int) {
        processMessagaAndAssertReply("start tur $vehicleName $odometer", reply = { it.contains("Navn på turen?") })
        processMessagaAndAssertReply("Gøy tur", reply = { it.contains("Sjekk aktiv tur") })
    }

    @Test
    fun startTripAfterOtherEvent() {
        processMessagaAndAssertReply(
            message = "tank blå testbil 20l 200kr 45678",
            reply = { it.contains("Registrert tanking") },
        )
        processMessagaAndAssertReply(
            message = "nei",
            reply = { it.contains("\uD83D\uDC4D") },
        )
        processMessagaAndAssertReply(
            message = "start tur blå testbil 45700",
            reply = { it.contains("Navn på turen?") },
        )
        processMessagaAndAssertReply(
            message = "Gøy tur",
            reply = { it.contains("Sjekk aktiv tur") },
            // reply = { it.contains("Tur 'Gøy tur' startet for blå testbil ved 45700") },
        )
    }

    @Test
    fun canEnterStuffPartly() {
        processMessagaAndAssertReply(
            message = "start tur",
            reply = { it.contains("Hvilken bil?") },
        )
        processMessagaAndAssertReply(
            message = "en testbil",
            reply = { it.contains("Kilometerstand?") },
        )
        processMessagaAndAssertReply(
            message = "45677",
            reply = { it.contains("Navn på turen") },
        )
        processMessagaAndAssertReply(
            message = "En annen tur",
            reply = { it.contains("Sjekk aktiv tur") },
            // reply = { it.contains("Tur 'En annen tur' startet for en testbil ved 45677") },
        )
    }

}
