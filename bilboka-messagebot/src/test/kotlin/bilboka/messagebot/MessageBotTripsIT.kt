package bilboka.messagebot;

import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test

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
