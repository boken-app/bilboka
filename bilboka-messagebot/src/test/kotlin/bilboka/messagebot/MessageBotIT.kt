package bilboka.messagebot;

import bilboka.core.user.domain.RegistrationKey
import bilboka.integration.autosys.dto.AutosysKjoretoyResponseDto
import bilboka.integration.autosys.dto.Kjoretoydata
import io.mockk.every
import org.assertj.core.api.Assertions
import org.jetbrains.exposed.v1.jdbc.transactions.transaction
import org.junit.jupiter.api.Nested
import org.junit.jupiter.api.Test

class MessageBotIT : AbstractMessageBotIT() {

    @Test
    fun canSayHei() {
        processMessagaAndAssertReply(
            message = "Hei",
            reply = "Hei"
        )
    }

    @Test
    fun canInfoWithNorwegianLetters() {
        processMessagaAndAssertReply(
            message = "Info blå testbil",
            reply = { it.contains("Bil-navn: blå testbil") },
        )
    }

    @Test
    fun reportGeneration() {
        processMessagaAndAssertReply(
            message = "tnk xc70 56789 34l 456kr",
            reply = { it.contains("Registrert tanking") }
        )
        skipFullTankQuestion()
        messageBot.processMessage("rapport xc70", validSender)

        Assertions.assertThat(testMessenger.fileSent).isNotNull
        Assertions.assertThat(testMessenger.recipient).isEqualTo(validSender)
    }

    @Test
    fun reportGenerationAsksForVehicle() {
        processMessagaAndAssertReply(
            message = "tnk xc70 56789 34l 456kr",
            reply = { it.contains("Registrert tanking") }
        )
        skipFullTankQuestion()
        processMessagaAndAssertReply(
            message = "rapport",
            reply = { it.contains("Hvilken bil?") }
        )

        messageBot.processMessage("xc70", validSender)

        Assertions.assertThat(testMessenger.fileSent).isNotNull
        Assertions.assertThat(testMessenger.recipient).isEqualTo(validSender)
    }

    @Nested
    inner class UserTests {
        @Test
        fun sendRegisterRequestRegisteredUser_saysAlreadyRegisteredAndIsReadyForOtherStuff() {
            processMessagaAndAssertReply(
                message = "registrer",
                reply = { it.contains("Du er allerede registrert") },
            )
            processMessagaAndAssertReply(
                message = "hei",
                reply = "Hei"
            )
        }

        @Test
        fun sendRegisterRequestUnregisteredUser_canRegister() {
            processMessagaAndAssertReply(
                message = "registrer",
                reply = { it.contains("Klar for registrering! Skriv din hemmelige kode") },
                sender = "3333"
            )
            processMessagaAndAssertReply(
                message = keyForNewUser,
                reply = { it.contains("Du er registrert!") },
                sender = "3333"
            )
            processMessagaAndAssertReply(
                message = "hei",
                reply = "Hei",
                sender = "3333"
            )
        }

        @Test
        fun usersCanRunRegisteringIndependently() {
            processMessagaAndAssertReply(
                message = "registrer",
                sender = "238845",
                reply = { it.contains("Klar for registrering! Skriv din hemmelige kode") }
            )
            processMessagaAndAssertReply(
                message = "registrer",
                sender = "838845",
                reply = { it.contains("Klar for registrering! Skriv din hemmelige kode") }
            )
            processMessagaAndAssertReply(
                message = "hei",
                reply = "Hei"
            )
        }

        @Test
        fun userRegisteredDuringConversation_isRecognized() {
            val sender = "4444"
            processMessagaAndAssertReply(
                message = "brukerinfo",
                reply = { it.contains("ikke en registrert bruker") },
                sender = sender
            )
            transaction {
                RegistrationKey.new {
                    user = userService.addUser("registrert_utenfra")
                    key = "nokkel_utenfra"
                }
            }
            userService.register(testMessenger.sourceID, sender, "nokkel_utenfra")

            processMessagaAndAssertReply(
                message = "Brukerinfo",
                reply = { it.contains("registrert_utenfra") },
                sender = sender
            )
        }

        @Test
        fun brukerinfo() {
            processMessagaAndAssertReply(
                message = "brukerinfo",
                reply = "Du er registrert! \n" +
                        "Brukernavn: tester_user"
            )
        }

        @Test
        fun PKKinfo() {
            every { akfDatautleveringConsumer.hentKjoretoydata(any()) } returns AutosysKjoretoyResponseDto(
                listOf(
                    Kjoretoydata(
                        periodiskKjoretoyKontroll = null
                    )
                )
            )
            processMessagaAndAssertReply(
                message = "PKK xc70",
                reply = "Ingen registert EU-godkjenning for xc 70"
            )
        }
    }

}
