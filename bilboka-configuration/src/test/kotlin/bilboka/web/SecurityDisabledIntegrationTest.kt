package bilboka.web

import bilboka.H2Test
import bilboka.security.AuthenticationFilter
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc
import org.springframework.context.ApplicationContext
import org.springframework.context.annotation.ComponentScan
import org.springframework.context.annotation.Configuration
import org.springframework.http.MediaType
import org.springframework.test.web.servlet.MockMvc
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.status

@SpringBootTest(
    webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
    classes = [SecurityDisabledIntegrationTest.TestConfig::class],
    properties = ["bilboka.web.enabled=false", "bilboka.web.private-key="],
)
@AutoConfigureMockMvc(addFilters = true)
class SecurityDisabledIntegrationTest : H2Test() {

    @Autowired
    private lateinit var mockMvc: MockMvc

    @Autowired
    private lateinit var context: ApplicationContext

    @Test
    fun `starter uten privatnøkkel og uten autentiseringsfilter`() {
        assertThat(context.getBeanNamesForType(AuthenticationFilter::class.java)).isEmpty()
    }

    @Test
    fun `beskyttet sti gir 401 selv med nøkkel`() {
        mockMvc.perform(
            get("/vehicles")
                .header("X-API-KEY", "hva som helst")
                .accept(MediaType.APPLICATION_JSON)
        )
            .andExpect(status().isUnauthorized)
    }

    @Test
    fun `åpen sti virker fortsatt`() {
        mockMvc.perform(
            get("/vehicles/sample")
                .accept(MediaType.APPLICATION_JSON)
        )
            .andExpect(status().isOk)
    }

    @Configuration
    @ComponentScan(basePackages = ["bilboka"])
    class TestConfig
}
