package bilboka.integration.giphy

import org.springframework.boot.context.properties.ConfigurationProperties
import org.springframework.boot.context.properties.EnableConfigurationProperties
import org.springframework.context.annotation.Configuration
import java.time.Duration

/**
 * Gif-er er bare moro, så API-nøkkelen er valgfri: uten den svarer boten at gif-er ikke er satt opp.
 *
 * @property rating den høyeste aldersgrensen på gif-ene Giphy kan gi (g, pg, pg-13 eller r).
 */
@ConfigurationProperties("giphy")
class GiphyProperties(
    val apiKey: String = "",
    val randomUrl: String = "https://api.giphy.com/v1/gifs/random",
    val rating: String = "g",
    val timeout: Duration = Duration.ofSeconds(5),
)

@Configuration
@EnableConfigurationProperties(GiphyProperties::class)
class GiphyConfig
