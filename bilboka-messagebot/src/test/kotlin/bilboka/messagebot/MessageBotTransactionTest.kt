package bilboka.messagebot

import bilboka.core.book.domain.BookEntry
import bilboka.core.vehicle.domain.FuelType
import io.mockk.every
import io.mockk.verify
import org.assertj.core.api.Assertions.assertThat
import org.jetbrains.exposed.v1.core.Transaction
import org.jetbrains.exposed.v1.core.statements.StatementInterceptor
import org.jetbrains.exposed.v1.jdbc.transactions.TransactionManager
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import java.io.IOException
import java.sql.SQLException

internal class MessageBotTransactionTest : AbstractMessageBotTest() {
    private val fuelMessage = "Drivstoff testbil 34567 30l 300kr"
    private lateinit var entry: BookEntry

    @BeforeEach
    fun setupEntry() {
        mockVehicle("testbil")
        entry = fuelEntry(vehicle("testbil", FuelType.DIESEL), odometer = 34567, amount = 30.0, costNOK = 300.0)
        mockAppendFuel { entry }
    }

    @Test
    fun repliesAreSentAfterTheTransaction() {
        val inTransaction = mutableListOf<Boolean>()
        every { botMessenger.sendMessage(any(), any()) } answers {
            inTransaction.add(TransactionManager.currentOrNull() != null)
        }

        messagebot.processMessage(fuelMessage, registeredSenderID)

        verifySentMessageContains("Registrert tanking")
        assertThat(inTransaction).containsExactly(false)
    }

    @Test
    fun commitFails_onlySendsErrorAndDoesNotRetry() {
        mockAppendFuel { failOnCommit(); entry }

        messagebot.processMessage(fuelMessage, registeredSenderID)

        verifyAppendedFuel(times = 1)
        verifySentMessageContains("Det skjedde noe feil")
        verify(exactly = 1) { botMessenger.sendMessage(any(), any()) }
        verify(exactly = 0) { botMessenger.sendOptions(any(), any(), any()) }
    }

    @Test
    fun commitFails_sameMessageCanBeSentAgain() {
        mockAppendFuel { failOnCommit(); entry }
        messagebot.processMessage(fuelMessage, registeredSenderID)
        mockAppendFuel { entry }

        messagebot.processMessage(fuelMessage, registeredSenderID)

        verifyAppendedFuel(times = 2)
        verifySentMessageContains("Registrert tanking")
    }

    @Test
    fun sendingReplyFails_isNotReportedAsFailedRegistration() {
        every { botMessenger.sendMessage(match { it.contains("Registrert") }, any()) } throws IOException("timeout")

        messagebot.processMessage(fuelMessage, registeredSenderID)

        verify(exactly = 0) { botMessenger.sendMessage(match { it.contains("feil") }, any()) }
        verify { botMessenger.sendOptions(match { it.contains("Full tank?") }, any(), registeredSenderID) }
    }

    private fun mockAppendFuel(result: () -> BookEntry) {
        every { book.appendFuelEntry(any(), any(), any(), any(), any(), any(), any(), any()) } answers { result() }
    }

    private fun verifyAppendedFuel(times: Int) {
        verify(exactly = times) { book.appendFuelEntry(any(), any(), any(), any(), any(), any(), any(), any()) }
    }

    private fun failOnCommit() {
        TransactionManager.current().registerInterceptor(object : StatementInterceptor {
            override fun beforeCommit(transaction: Transaction) {
                throw SQLException("could not serialize access", "40001")
            }
        })
    }
}
