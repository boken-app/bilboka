package bilboka.config

import org.springframework.boot.context.properties.ConfigurationProperties

/**
 * Settings for the REST API.
 *
 * @property enabled whether API key authentication is on. When off, all paths that require login return 401.
 * @property privateKey RSA private key (PKCS#8, PEM or plain Base64) used to decrypt the API keys.
 * Required when [enabled] is true.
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
