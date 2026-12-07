package bilboka.integration.autosys

import jakarta.validation.constraints.NotBlank
import org.springframework.boot.context.properties.ConfigurationProperties
import org.springframework.boot.context.properties.EnableConfigurationProperties
import org.springframework.context.annotation.Configuration
import org.springframework.validation.annotation.Validated

@ConfigurationProperties("autosys")
@Validated
class AutosysProperties(
    @field:NotBlank val akfDatautleveringUrl: String,
    @field:NotBlank val apiKey: String,
)

@Configuration
@EnableConfigurationProperties(AutosysProperties::class)
class AutosysConfig
