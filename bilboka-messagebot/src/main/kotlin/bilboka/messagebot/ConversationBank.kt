package bilboka.messagebot

import java.time.Duration
import java.time.Instant

/** Pågående samtaler, én per avsender og meldingskilde. */
internal class ConversationBank(
    private val idleTimeout: Duration = Duration.ofDays(1)
) {
    private val conversations = mutableMapOf<String, Conversation>()

    fun find(sender: String, sourceID: String): Conversation? {
        return conversations[key(sender, sourceID)]
    }

    fun initiate(conversation: Conversation): Conversation {
        conversations[key(conversation.senderID, conversation.getSource())] = conversation
        return conversation
    }

    fun remove(conversation: Conversation) {
        conversations.remove(key(conversation.senderID, conversation.getSource()))
    }

    /** Glemmer samtaler som har vært stille lenge. Samtaler med en pågående dialog beholdes. */
    fun removeIdle(now: Instant = Instant.now()) {
        conversations.values.removeIf { it.claimingCommand() == null && it.lastActivity.plus(idleTimeout).isBefore(now) }
    }

    fun reset() {
        conversations.clear()
    }

    fun size(): Int {
        return conversations.size
    }

    private fun key(sender: String, sourceID: String): String {
        return "$sourceID-$sender"
    }
}
