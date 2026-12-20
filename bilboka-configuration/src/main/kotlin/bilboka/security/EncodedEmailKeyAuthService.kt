package bilboka.security

import bilboka.config.WebProperties
import bilboka.core.user.UserService
import org.slf4j.Logger
import org.slf4j.LoggerFactory
import org.springframework.boot.autoconfigure.condition.ConditionalOnBooleanProperty
import org.springframework.security.access.AccessDeniedException
import org.springframework.security.authentication.BadCredentialsException
import org.springframework.security.core.authority.AuthorityUtils
import org.springframework.stereotype.Service
import java.security.GeneralSecurityException
import java.security.KeyFactory
import java.security.PrivateKey
import java.security.spec.PKCS8EncodedKeySpec
import java.util.*
import javax.crypto.Cipher
import jakarta.servlet.http.HttpServletRequest

// TODO Før API-et tas i bruk: bytt til tilfeldige nøkler per bruker, som lagres hashet og kan trekkes tilbake
@Service
@ConditionalOnBooleanProperty("bilboka.web.enabled")
class EncodedEmailKeyAuthService(
    private val userService: UserService,
    webProperties: WebProperties,
) {
    // Read once at startup, so an invalid key stops startup instead of causing an error on every request
    private val privateKey: PrivateKey = parsePrivateKey(webProperties.privateKey.orEmpty())

    companion object {
        const val AUTH_TOKEN_HEADER = "X-API-KEY"
        private val log: Logger = LoggerFactory.getLogger(EncodedEmailKeyAuthService::class.java)
    }

    fun hasApiKey(request: HttpServletRequest): Boolean =
        !request.getHeader(AUTH_TOKEN_HEADER).isNullOrBlank()

    fun getAuthentication(request: HttpServletRequest): ApiKeyAuthentication {
        val token = request.getHeader(AUTH_TOKEN_HEADER)
        val decodedEmail = token?.let { decodeTokenToEmail(it) }
            ?: throw BadCredentialsException("Invalid or missing API key")
        val user = getUserByEmail(decodedEmail)
            ?: throw AccessDeniedException("User $decodedEmail has no access")
        return ApiKeyAuthentication(user, AuthorityUtils.NO_AUTHORITIES)
    }

    private fun decodeTokenToEmail(token: String): String? {
        val decryptedBytes = try {
            val cipher = Cipher.getInstance("RSA/ECB/OAEPPadding")
                .apply { init(Cipher.DECRYPT_MODE, privateKey) }
            cipher.doFinal(Base64.getDecoder().decode(token.trim()))
        } catch (e: IllegalArgumentException) { // Not valid Base64
            throw BadCredentialsException("API key is not valid Base64", e)
        } catch (e: GeneralSecurityException) { // Cannot be decrypted with our key
            throw BadCredentialsException("API key could not be decrypted", e)
        }

        return String(decryptedBytes)
            .getAsEmail()
            .also {
                if (it != null) log.debug("Dekryptert token til epost {}", it)
                else log.info("Dekryptert token er ikke en gyldig epost")
            }
    }

    private fun parsePrivateKey(pem: String): PrivateKey {
        val base64 = pem
            .replace("-----BEGIN PRIVATE KEY-----", "")
            .replace("-----END PRIVATE KEY-----", "")
            .replace("\\s".toRegex(), "")

        return try {
            KeyFactory.getInstance("RSA").generatePrivate(PKCS8EncodedKeySpec(Base64.getDecoder().decode(base64)))
        } catch (e: Exception) {
            throw IllegalStateException("bilboka.web.private-key (WEB_PRIVATE_KEY) er ikke en gyldig RSA-privatnøkkel (PKCS#8)", e)
        }
    }

    fun String.getAsEmail(): String? {
        return if (this.isNotEmpty())
            Regex("^[a-zA-Z0-9._%+-]+@[a-zA-Z0-9.-]+\\.[a-zA-Z]{2,}\$").matchEntire(this)?.value
        else null
    }

    fun getUserByEmail(email: String?): String? {
        return email?.let { userService.findUserByRegistration("web_email", it)?.username }
    }
}
