package bilboka.integration.autosys.consumer

import bilboka.integration.autosys.AutosysProperties
import bilboka.integration.autosys.dto.AutosysKjoretoyResponseDto
import bilboka.integration.autosys.dto.KjoretoyId
import bilboka.integration.autosys.dto.Kjoretoydata
import tools.jackson.module.kotlin.jacksonObjectMapper
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.*
import org.junit.jupiter.api.Assertions.*
import java.time.Duration
import java.util.concurrent.TimeUnit

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
internal class AkfDatautleveringConsumerTest {
    private val mapper = jacksonObjectMapper()

    lateinit var akfDatautleveringConsumer: AkfDatautleveringConsumer
    lateinit var testUrl: String
    lateinit var mockBackEnd: MockWebServer

    val apiKey: String = "testApiKey"

    @BeforeAll
    fun setUp() {
        mockBackEnd = MockWebServer()
        mockBackEnd.start()
    }

    @AfterAll
    fun tearDown() {
        mockBackEnd.shutdown()
    }

    @BeforeEach
    fun initialize() {
        testUrl = String.format(
            "http://localhost:%s",
            mockBackEnd.port
        )
        akfDatautleveringConsumer = AkfDatautleveringConsumer(
            AutosysProperties(akfDatautleveringUrl = testUrl, apiKey = apiKey)
        )
    }

    @Test
    fun hentKjoretoydata_correctGetCall() {
        // Arrange
        mockBackEnd.enqueue(
            MockResponse()
                .setBody(
                    mapper.writeValueAsString(
                        AutosysKjoretoyResponseDto(
                            listOf(
                                Kjoretoydata(
                                    kjoretoyId = KjoretoyId(kjennemerke = "AB123")
                                )
                            )
                        )
                    )
                )
                .addHeader("Content-Type", "application/json")
        )

        // Act
        val kjoretoydata = akfDatautleveringConsumer.hentKjoretoydata("AB12345")

        assertThat(kjoretoydata.kjoretoydataListe.first().kjoretoyId?.kjennemerke).isEqualTo("AB123")

        val takeRequest = mockBackEnd.takeRequest()

        assertThat(takeRequest.method).isEqualTo("GET")
        assertThat(takeRequest.requestUrl.toString()).contains("kjennemerke")
        assertThat(takeRequest.requestUrl.toString()).contains("AB12345")
        assertThat(takeRequest.headers["SVV-Authorization"]).contains("Apikey $apiKey")

    }

    @Test
    fun hentKjoretoydata_slowResponse_throwsFeilet() {
        mockBackEnd.enqueue(MockResponse().setBody("{}").setHeadersDelay(2, TimeUnit.SECONDS))
        val impatientConsumer = AkfDatautleveringConsumer(
            AutosysProperties(akfDatautleveringUrl = testUrl, apiKey = apiKey, timeout = Duration.ofMillis(100))
        )

        val exception = assertThrows<KjoretoydataFeiletException> {
            impatientConsumer.hentKjoretoydata("AB12345")
        }

        mockBackEnd.takeRequest()
        assertThat(exception.message).isEqualTo("Fikk ikke svar fra Autosys")
    }

    @Test
    fun hentKjoretoydata_httpError_throwsFeilet() {
        mockBackEnd.enqueue(MockResponse().setResponseCode(500).setBody("Nede for vedlikehold"))

        val exception = assertThrows<KjoretoydataFeiletException> {
            akfDatautleveringConsumer.hentKjoretoydata("AB12345")
        }

        mockBackEnd.takeRequest()
        assertThat(exception.message).contains("500").contains("Nede for vedlikehold")
    }
}
