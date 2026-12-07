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

@Service
@ConditionalOnBooleanProperty("bilboka.web.enabled")
class EncodedEmailKeyAuthService(
    private val userService: UserService,
    private val webProperties: WebProperties,
) {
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
                .apply { init(Cipher.DECRYPT_MODE, privateKey()) }
            cipher.doFinal(Base64.getDecoder().decode(token.trim()))
        } catch (e: IllegalArgumentException) { // Ikke gyldig Base64
            throw BadCredentialsException("API key is not valid Base64", e)
        } catch (e: GeneralSecurityException) { // Kan ikke dekrypteres med vår nøkkel
            throw BadCredentialsException("API key could not be decrypted", e)
        }

        return String(decryptedBytes)
            .getAsEmail()
            .also {
                if (it != null) log.debug("Dekryptert token til epost {}", it)
                else log.info("Dekryptert token er ikke en gyldig epost")
            }
    }

    fun privateKey(): PrivateKey {
        val privateKeyPEM = webProperties.privateKey.orEmpty()
            .replace("-----BEGIN PRIVATE KEY-----", "")
            .replace("-----END PRIVATE KEY-----", "")
            .replace("\\s".toRegex(), "")

        val encoded = Base64.getDecoder().decode(privateKeyPEM)
        val keySpec = PKCS8EncodedKeySpec(encoded)
        val keyFactory = KeyFactory.getInstance("RSA")

        return keyFactory.generatePrivate(keySpec)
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
