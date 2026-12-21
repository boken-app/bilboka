package bilboka.messagebot.commands

import bilboka.messagebot.Conversation
import bilboka.messagebot.commands.common.keywords
import bilboka.messagebot.commands.common.CarBookCommand

internal class UndoLast : CarBookCommand() {
    private val matcher = keywords("angre", "neida", "feil", "tulla")

    override fun isMatch(message: String): Boolean {
        return matcher.containsMatchIn(message)
    }

    override fun execute(conversation: Conversation, message: String) {
        conversation.undoLast()
        conversation.sendReply("Angret 🚮")
    }

}
