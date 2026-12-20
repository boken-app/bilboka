package bilboka.messenger.service

import bilboka.messenger.MessengerProperties
import org.springframework.stereotype.Component
import java.security.MessageDigest
import java.util.HexFormat
import javax.crypto.Mac
import javax.crypto.spec.SecretKeySpec

/** Sjekker at en melding er signert av Facebook med hemmeligheten til appen vår. */
@Component
class WebhookSignatureVerifier(
    private val messengerProperties: MessengerProperties
) {
    fun isValid(body: ByteArray, signature: String): Boolean {
        val expected = "sha256=${HexFormat.of().formatHex(hmacSha256(body))}"
        // Tar like lang tid uansett hvor mye som stemmer, så signaturen ikke kan gjettes tegn for tegn
        return MessageDigest.isEqual(expected.toByteArray(), signature.toByteArray())
    }

    private fun hmacSha256(body: ByteArray): ByteArray =
        Mac.getInstance("HmacSHA256")
            .apply { init(SecretKeySpec(messengerProperties.appSecret.toByteArray(), "HmacSHA256")) }
            .doFinal(body)
}
