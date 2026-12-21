package bilboka.messagebot

import bilboka.core.user.domain.User
import bilboka.messagebot.commands.common.ChatCommand
import bilboka.messagebot.commands.common.ChatState
import bilboka.messagebot.commands.common.Undoable
import org.slf4j.LoggerFactory
import java.time.Duration
import java.time.Instant

internal class Conversation(
    val senderID: String,
    val botMessenger: BotMessenger
) {
    private val logger = LoggerFactory.getLogger(javaClass)

    /** Hentes på nytt for hver melding, så den hører til den åpne transaksjonen. */
    var user: User? = null

    private val duplicateBuster = DuplicateBuster(senderID)

    /** Handlingen som kan angres med neste melding. */
    private var undoable: UndoableEvent<Any>? = null

    /** Handlingen fra forrige melding, som [keepUndoable] kan gjøre angrelig igjen. */
    private var previousUndoable: UndoableEvent<Any>? = null

    /** Tidspunktet for siste melding fra brukeren. */
    var lastActivity: Instant = Instant.now()
        private set
    private val pendingReplies = mutableListOf<() -> Unit>()
    internal var claim: ConversationClaim<ChatCommand>? = null

    fun getSource(): String {
        return botMessenger.sourceID
    }

    fun withWhom(): User {
        return user
            ?: throw DontKnowWithWhomException("Samtalen kjenner ikke til bruker med id $senderID for meldingskilde ${getSource()}")
    }

    /** Svarene samles opp og sendes først med [sendPendingReplies], når transaksjonen er fullført. */
    fun sendReply(message: String) {
        sendPlainReply(message.run { if (undoable != null) "✅ $this" else this })
    }

    fun sendPlainReply(message: String) {
        pendingReplies.add {
            logger.debug("[meldingslogg] Sender melding '$message'")
            botMessenger.sendMessage(message, senderID)
        }
    }

    fun replyWithOptions(message: String, vararg options: Pair<String, String>) {
        pendingReplies.add {
            logger.debug("[meldingslogg] Sender melding '$message' med ${options.size} svaralternativer")
            botMessenger.sendOptions(message, options.asList(), senderID)
        }
    }

    /**
     * Bildet hentes først når svarene sendes, så oppslaget ikke skjer i transaksjonen.
     * Finnes det ikke noe bilde, eller oppslaget feiler, sendes [fallbackMessage] i stedet.
     */
    fun sendImage(fallbackMessage: String, findImage: () -> ImageReply?) {
        pendingReplies.add {
            val image = try {
                findImage()
            } catch (e: Exception) {
                logger.warn("Klarte ikke å finne bilde å sende", e)
                null
            }
            if (image != null) {
                logger.debug("[meldingslogg] Sender bilde ${image.url}")
                botMessenger.sendImage(image.url, senderID)
                image.caption?.let { botMessenger.sendMessage(it, senderID) }
            } else {
                botMessenger.sendMessage(fallbackMessage, senderID)
            }
        }
    }

    fun sendPdf(file: ByteArray, fileName: String) {
        pendingReplies.add {
            logger.debug("[meldingslogg] Sender pdf $fileName")
            botMessenger.sendPdf(
                file,
                "$fileName.pdf",
                senderID
            )
        }
    }

    /** Dataene er allerede lagret her, så feil ved sending logges bare. */
    fun sendPendingReplies() {
        val replies = pendingReplies.toList()
        pendingReplies.clear()
        replies.forEach {
            try {
                it()
            } catch (e: Exception) {
                logger.error("Klarte ikke å sende svar til $senderID", e)
            }
        }
    }

    fun validate(message: String) {
        lastActivity = Instant.now()
        duplicateBuster.catchDuplicates(message)
    }

    fun <T : ChatState> claim(by: ChatCommand, state: T) {
        logger.debug("Claimed by: ${by.javaClass.name}")
        this.claim = ConversationClaim(by, state)
    }

    inline fun <reified T : ChatState> withdrawClaim(by: ChatCommand): T? {
        if (claimedBy(by)) {
            logger.debug("Claim withdrawn: ${by.javaClass.name}")
            return claim?.state.also { unclaim() } as T
        }
        return null
    }

    fun claimingCommand(): ChatCommand? {
        return claim?.claimedBy
    }

    fun claimedBy(by: ChatCommand): Boolean {
        return claim?.claimedBy == by
    }

    fun unclaim() {
        this.claim = null
    }

    fun undoLast() {
        val event = undoable ?: throw NothingToUndoException("Ingen handling å angre")
        event.action.undo(event.item)
        undoable = null
        previousUndoable = null
    }

    @Suppress("UNCHECKED_CAST")
    fun <T : Any> setUndoable(action: Undoable<T>, item: T) {
        undoable = UndoableEvent(action, item) as UndoableEvent<Any>
    }

    /** Kalles før hver kommando unntatt angring: bare handlingen fra forrige melding kan angres. */
    fun resetUndoable() {
        previousUndoable = undoable
        undoable = null
    }

    /** Lar handlingen fra forrige melding fortsatt kunne angres, f.eks. i en oppfølgingsdialog. */
    fun keepUndoable() {
        undoable = previousUndoable
    }

    internal class DuplicateBuster(private val sender: String) {
        private val timeout = Duration.ofSeconds(10)
        private var last: String? = null
        private var lastTime: Instant = Instant.now().minus(timeout)

        fun catchDuplicates(message: String) {
            if (isDuplicate(message, sender)) {
                throw StopRepeatingYourselfException()
            } else {
                updateLastWith(message, sender)
            }
        }

        private fun isDuplicate(message: String, sender: String) =
            last == identifier(message, sender) && Instant.now().isBefore(lastTime.plus(timeout))

        private fun updateLastWith(message: String, sender: String) {
            lastTime = Instant.now()
            last = identifier(message, sender)
        }

        private fun identifier(message: String, sender: String) = "$sender:$message"
    }
}

/** Et bilde å sende, med en eventuell [caption] som sendes som egen melding etter det. */
internal data class ImageReply(val url: String, val caption: String? = null)

internal data class UndoableEvent<T : Any>(val action: Undoable<T>, val item: T)

internal data class ConversationClaim<T : ChatCommand>(val claimedBy: T, val state: ChatState?)

class StopRepeatingYourselfException : RuntimeException()
class DontKnowWithWhomException(message: String) : RuntimeException(message)
class NothingToUndoException(message: String) : ImpossibleChatActionException(message)
