package bilboka.config

import org.springframework.boot.context.properties.ConfigurationProperties

/**
 * Innstillinger for REST-APIet.
 *
 * @property privateKey RSA-privatnøkkel (PKCS#8, PEM eller ren Base64) som API-nøklene dekrypteres med.
 */
@ConfigurationProperties("bilboka.web")
class WebProperties(
    val privateKey: String? = null,
)
