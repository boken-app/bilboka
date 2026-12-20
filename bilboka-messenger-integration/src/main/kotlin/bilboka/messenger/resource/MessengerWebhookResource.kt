package bilboka.messenger.resource

import bilboka.messenger.MessengerProperties
import bilboka.messenger.dto.MessengerWebhookRequest
import bilboka.messenger.service.IncomingMessageQueue
import bilboka.messenger.service.WebhookSignatureVerifier
import org.slf4j.LoggerFactory
import org.springframework.http.HttpStatus
import org.springframework.http.ResponseEntity
import org.springframework.web.bind.annotation.*
import tools.jackson.core.JacksonException
import tools.jackson.databind.json.JsonMapper

object MessengerWebhookConfig {
    const val WEBHOOK_URL = "webhook"
    const val SUBSCRIBE_MODE = "subscribe"
    const val PAGE_SUBSCRIPTION = "page"
    const val EVENT_RECEIVED_RESPONSE = "EVENT_RECEIVED"
}

@RestController
@RequestMapping(MessengerWebhookConfig.WEBHOOK_URL)
class MessengerWebhookResource(
    private val messengerProperties: MessengerProperties,
    private val incomingMessageQueue: IncomingMessageQueue,
    private val signatureVerifier: WebhookSignatureVerifier,
    private val jsonMapper: JsonMapper
) {
    private val logger = LoggerFactory.getLogger(javaClass)

    @GetMapping
    fun get(
        @RequestParam(name = "hub.verify_token") token: String,
        @RequestParam(name = "hub.challenge") challenge: String,
        @RequestParam(name = "hub.mode") mode: String
    ): ResponseEntity<String> {
        if (messengerProperties.verifyToken == token && MessengerWebhookConfig.SUBSCRIBE_MODE == mode) {
            logger.info("Webhook verified!")
            return ResponseEntity.ok(challenge)
        }
        logger.info("Webhook rejected!")
        return ResponseEntity.status(HttpStatus.FORBIDDEN).build()
    }

    /** Tar imot innholdet som bytes, siden signaturen gjelder nøyaktig det Facebook sendte. */
    @PostMapping
    fun post(
        @RequestHeader("x-hub-signature-256") signature: String,
        @RequestBody body: ByteArray,
    ): ResponseEntity<String> {
        if (!signatureVerifier.isValid(body, signature)) {
            logger.warn("Signatur ugyldig!")
            return ResponseEntity.status(HttpStatus.FORBIDDEN).build()
        }
        val request = try {
            jsonMapper.readValue(body, MessengerWebhookRequest::class.java)
        } catch (e: JacksonException) {
            logger.warn("Kunne ikke lese melding fra Facebook", e)
            return ResponseEntity.badRequest().build()
        }
        return handle(request)
    }

    private fun handle(request: MessengerWebhookRequest): ResponseEntity<String> {
        return if (MessengerWebhookConfig.PAGE_SUBSCRIPTION == request.requestObject) {
            logger.info("Handling incoming page request!")
            val allAccepted = request.entry.all {
                logger.trace("Received entry payload: {}", it)
                incomingMessageQueue.enqueue(it)
            }
            if (allAccepted) {
                ResponseEntity.ok(MessengerWebhookConfig.EVENT_RECEIVED_RESPONSE)
            } else {
                // Facebook sender da alt på nytt. De som allerede er tatt imot, gjenkjennes som duplikater.
                ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE).build()
            }
        } else {
            logger.warn("Unknown request object {}. Replying not found!", request.requestObject)
            ResponseEntity.status(HttpStatus.NOT_FOUND).build()
        }
    }
}
