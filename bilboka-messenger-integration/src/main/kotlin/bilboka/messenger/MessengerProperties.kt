package bilboka.messenger

import jakarta.validation.constraints.NotBlank
import org.springframework.boot.context.properties.ConfigurationProperties
import org.springframework.boot.context.properties.EnableConfigurationProperties
import org.springframework.context.annotation.Configuration
import org.springframework.validation.annotation.Validated

@ConfigurationProperties("messenger")
@Validated
class MessengerProperties(
    @field:NotBlank val verifyToken: String,
    @field:NotBlank val pageAccessToken: String,
    @field:NotBlank val sendUrl: String,
    @field:NotBlank val profileUrl: String,
    @field:NotBlank val appSecret: String,
)

@Configuration
@EnableConfigurationProperties(MessengerProperties::class)
class MessengerConfig
