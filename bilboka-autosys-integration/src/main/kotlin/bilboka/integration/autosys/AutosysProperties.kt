package bilboka.integration.autosys

import jakarta.validation.constraints.NotBlank
import org.springframework.boot.context.properties.ConfigurationProperties
import org.springframework.boot.context.properties.EnableConfigurationProperties
import org.springframework.context.annotation.Configuration
import org.springframework.validation.annotation.Validated
import java.time.Duration

/**
 * @property timeout hvor lenge et oppslag kan ta totalt. Chatboten behandler én melding om gangen, så et tregt
 * oppslag forsinker alle brukerne.
 */
@ConfigurationProperties("autosys")
@Validated
class AutosysProperties(
    @field:NotBlank val akfDatautleveringUrl: String,
    @field:NotBlank val apiKey: String,
    val timeout: Duration = Duration.ofSeconds(5),
)

@Configuration
@EnableConfigurationProperties(AutosysProperties::class)
class AutosysConfig
