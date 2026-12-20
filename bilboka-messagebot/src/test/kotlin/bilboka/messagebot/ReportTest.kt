package bilboka.messagebot

import io.mockk.Called
import io.mockk.every
import io.mockk.verify
import org.junit.jupiter.api.Test
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.ValueSource


internal class ReportTest : AbstractMessageBotTest() {

    @Test
    fun getReport() {
        val vehicle = mockVehicle("databil")
        every { book.getReport(vehicle) } returns "rapport-test".toByteArray()

        messagebot.processMessage("rapport databil", registeredSenderID)

        verify { book.getReport(any()) }
        verify { botMessenger.sendPdf(any(), any(), registeredSenderID) }
    }

    @Test
    fun getReportForYear() {
        val vehicle = mockVehicle("databil")
        every { book.getReport(vehicle, any()) } returns "rapport-test".toByteArray()

        messagebot.processMessage("rapport 2018 databil", registeredSenderID)

        verify { book.getReport(any(), 2018) }
        verify { botMessenger.sendPdf(any(), any(), registeredSenderID) }
    }

    @Test
    fun getMaintenanceReport() {
        val vehicle = mockVehicle("databil")
        every { book.getMaintenanceReport(vehicle) } returns "rapport-test".toByteArray()

        messagebot.processMessage("rapport vedlikehold databil", registeredSenderID)

        verify { book.getMaintenanceReport(any()) }
        verify { botMessenger.sendPdf(any(), any(), registeredSenderID) }
    }

    @ParameterizedTest
    @ValueSource(strings = ["tur-rapport databil", "Turrapport databil", "tur rapport databil", "rapport turer databil", "rapport databil tur"])
    fun getTripReport(message: String) {
        val vehicle = mockVehicle("databil")
        every { tripService.getTripReport(vehicle, null) } returns "rapport-test".toByteArray()

        messagebot.processMessage(message, registeredSenderID)

        verify { tripService.getTripReport(vehicle, null) }
        verify { botMessenger.sendPdf(any(), "turrapport_databil.pdf", registeredSenderID) }
        verify { book wasNot Called }
    }

    @ParameterizedTest
    @ValueSource(strings = ["tur-rapport 2018 databil", "turrapport 2018 databil"])
    fun getTripReportForYear(message: String) {
        val vehicle = mockVehicle("databil")
        every { tripService.getTripReport(vehicle, 2018) } returns "rapport-test".toByteArray()

        messagebot.processMessage(message, registeredSenderID)

        verify { botMessenger.sendPdf(any(), "turrapport2018_databil.pdf", registeredSenderID) }
    }

    @Test
    fun getTripReport_asksForVehicleAndKeepsYear() {
        val vehicle = mockVehicle("databil")
        every { tripService.getTripReport(vehicle, 2018) } returns "rapport-test".toByteArray()

        messagebot.processMessage("tur-rapport 2018", registeredSenderID)
        verifySentMessageContains("Hvilken bil?")
        messagebot.processMessage("databil", registeredSenderID)

        verify { botMessenger.sendPdf(any(), "turrapport2018_databil.pdf", registeredSenderID) }
    }

    @Test
    fun getTripReport_noTrips() {
        val vehicle = mockVehicle("databil")
        every { tripService.getTripReport(vehicle, null) } returns null

        messagebot.processMessage("tur-rapport databil", registeredSenderID)

        verifySentMessageContains("Ingenting å rapportere")
    }

    @Test
    fun vehicleNameContainingTur_givesRegularReport() {
        val vehicle = mockVehicle("saturn")
        every { book.getReport(vehicle) } returns "rapport-test".toByteArray()

        messagebot.processMessage("rapport saturn", registeredSenderID)

        verify { book.getReport(vehicle) }
        verify { tripService wasNot Called }
    }

    @Test
    fun getReportNotRegistered() {
        messagebot.processMessage("rapport", unregisteredSenderID)

        verify { book wasNot Called }
    }

}
