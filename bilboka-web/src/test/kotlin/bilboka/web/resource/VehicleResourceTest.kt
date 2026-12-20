package bilboka.web.resource

import bilboka.core.vehicle.VehicleMissingDataException
import bilboka.core.vehicle.VehicleService
import bilboka.core.vehicle.domain.Vehicle
import bilboka.core.vehicle.domain.Vehicles
import bilboka.integration.autosys.consumer.KjoretoydataFeiletException
import bilboka.integration.autosys.consumer.KjoretoydataIngenTreffException
import bilboka.integration.autosys.dto.Kjoretoydata
import io.mockk.every
import io.mockk.impl.annotations.MockK
import io.mockk.junit5.MockKExtension
import io.mockk.mockk
import org.assertj.core.api.Assertions.assertThat
import org.jetbrains.exposed.v1.core.dao.id.EntityID
import org.jetbrains.exposed.v1.dao.exceptions.EntityNotFoundException
import org.jetbrains.exposed.v1.jdbc.transactions.TransactionManager
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.extension.ExtendWith
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.MethodSource
import org.springframework.test.web.servlet.MockMvc
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.status
import org.springframework.test.web.servlet.setup.MockMvcBuilders
import java.net.SocketTimeoutException

@ExtendWith(MockKExtension::class)
class VehicleResourceTest : H2Test() { // TODO burde ikke trenge H2 her.

    private lateinit var mockMvc: MockMvc

    @MockK
    private lateinit var vehicleService: VehicleService

    @BeforeEach
    fun setup() {
        mockMvc = MockMvcBuilders
            .standaloneSetup(VehicleResource(vehicleService))
            .build()
    }

    @Test
    fun `sample should return list of vehicles with correct URL`() {
        mockMvc.perform(get("/vehicles/sample"))
            .andExpect(status().isOk)
    }

    @Test
    fun `sampleById should return vehicle when ID is valid`() {
        mockMvc.perform(get("/vehicles/1/sample"))
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.id").value(1))
    }

    @Test
    fun `should return empty list`() {
        every { vehicleService.getVehicles() } returns emptyList()
        mockMvc.perform(get("/vehicles"))
            .andExpect(status().isOk)
    }

    @Test
    fun `should return 400 if letters in id`() {
        mockMvc.perform(get("/vehicles/something"))
            .andExpect(status().isBadRequest)
    }

    @Test
    fun `should return vehicle when ID is valid`() {
        mockVehicle()
        mockAutosys { mockk(relaxed = true) }
        mockMvc.perform(get("/vehicles/1"))
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.id").value(1))
    }

    @ParameterizedTest
    @MethodSource("autosysExceptions")
    fun `should return vehicle without Autosys data when lookup fails`(exception: Exception) {
        mockVehicle()
        mockAutosys { throw exception }
        mockMvc.perform(get("/vehicles/1"))
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.id").value(1))
            .andExpect(jsonPath("$.regStatus").value("UKJENT"))
    }

    @Test
    fun `should not call Autosys inside a transaction`() {
        val inTransaction = mutableListOf<Boolean>()
        mockVehicle()
        mockAutosys {
            inTransaction.add(TransactionManager.currentOrNull() != null)
            mockk(relaxed = true)
        }
        mockMvc.perform(get("/vehicles/1"))
            .andExpect(status().isOk)
        assertThat(inTransaction).containsExactly(false)
    }

    @Test
    fun `should return 404 when vehicle does not exist`() {
        every { vehicleService.getVehicleById(1) } throws EntityNotFoundException(EntityID(1, Vehicles), Vehicle)
        mockMvc.perform(get("/vehicles/1"))
            .andExpect(status().isNotFound)
    }

    @Test
    fun `sampleById should return not found when ID is invalid`() {
        mockMvc.perform(get("/vehicles/non-existent-id/sample"))
            .andExpect(status().isNotFound)
    }

    private fun mockVehicle() {
        every { vehicleService.getVehicleById(1) } returns mockk(relaxed = true) {
            every { id } returns EntityID(1, Vehicles)
        }
    }

    private fun mockAutosys(answer: () -> Kjoretoydata) {
        every { vehicleService.getAutosysKjoretoydata(any<String>()) } answers { answer() }
        every { vehicleService.getAutosysKjoretoydata(any<Vehicle>()) } answers { answer() }
    }

    companion object {
        @JvmStatic
        fun autosysExceptions() = listOf(
            KjoretoydataIngenTreffException("Ingen treff"),
            KjoretoydataFeiletException("Feil fra Autosys"),
            VehicleMissingDataException("Mangler registreringsnummer"),
            SocketTimeoutException("timeout"),
        )
    }
}
