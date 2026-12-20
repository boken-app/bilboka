package bilboka.config

import org.springframework.boot.context.properties.ConfigurationProperties

/**
 * Innstillinger for REST-APIet.
 *
 * @property enabled om API-nøkkel-autentisering er på. Er den av, gir alle stier som krever innlogging 401.
 * @property privateKey RSA-privatnøkkel (PKCS#8, PEM eller ren Base64) som API-nøklene dekrypteres med.
 * Påkrevd når [enabled] er true.
 */
@ConfigurationProperties("bilboka.web")
class WebProperties(
    val enabled: Boolean = false,
    val privateKey: String? = null,
) {
    init {
        require(!enabled || !privateKey.isNullOrBlank()) {
            "bilboka.web.private-key (WEB_PRIVATE_KEY) må settes når bilboka.web.enabled er true"
        }
    }
}
