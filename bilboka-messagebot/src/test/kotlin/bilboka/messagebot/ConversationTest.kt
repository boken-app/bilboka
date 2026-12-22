package bilboka.messagebot

import bilboka.messagebot.commands.common.ChatState
import bilboka.messagebot.commands.common.GeneralChatCommand
import bilboka.messagebot.commands.common.Undoable
import io.mockk.every
import io.mockk.mockk
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Nested
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import java.time.Duration
import java.time.Instant

class ConversationTest {

    private val botMessenger = mockk<BotMessenger> { every { sourceID } returns "test" }
    private val undone = mutableListOf<Int>()
    private val action = object : Undoable<Int> {
        override fun undo(item: Int) {
            undone.add(item)
        }
    }

    private fun conversation(sender: String = "1") = Conversation(sender, botMessenger)

    @Nested
    inner class Undo {
        @Test
        fun canUndoWithNextMessage() {
            val conversation = conversation()
            conversation.setUndoable(action, 1)

            conversation.undoLast()

            assertThat(undone).containsExactly(1)
        }

        @Test
        fun canOnlyUndoOnce() {
            val conversation = conversation()
            conversation.setUndoable(action, 1)
            conversation.undoLast()

            assertThrows<NothingToUndoException> { conversation.undoLast() }
        }

        @Test
        fun cannotUndoAfterAnotherCommand() {
            val conversation = conversation()
            conversation.setUndoable(action, 1)
            conversation.resetUndoable()

            assertThrows<NothingToUndoException> { conversation.undoLast() }
        }

        @Test
        fun keepUndoable_restoresActionFromPreviousMessage() {
            val conversation = conversation()
            conversation.setUndoable(action, 1)
            conversation.resetUndoable()
            conversation.keepUndoable()

            conversation.undoLast()

            assertThat(undone).containsExactly(1)
        }

        @Test
        fun keepUndoable_doesNotRestoreOlderActions() {
            val conversation = conversation()
            conversation.setUndoable(action, 1)
            conversation.resetUndoable()
            conversation.resetUndoable()
            conversation.keepUndoable()

            assertThrows<NothingToUndoException> { conversation.undoLast() }
        }
    }

    @Nested
    inner class Bank {
        private val bank = ConversationBank(Duration.ofHours(1))
        private val later = Instant.now().plus(Duration.ofHours(2))

        @Test
        fun removesIdleConversations() {
            bank.initiate(conversation("1"))

            bank.removeIdle(later)

            assertThat(bank.find("1", "test")).isNull()
        }

        @Test
        fun keepsActiveConversations() {
            bank.initiate(conversation("1"))

            bank.removeIdle(Instant.now())

            assertThat(bank.find("1", "test")).isNotNull
        }

        @Test
        fun keepsIdleConversationsWithOngoingDialog() {
            val conversation = bank.initiate(conversation("1"))
            conversation.claim(object : GeneralChatCommand() {
                override fun isMatch(message: String) = false
                override fun execute(conversation: Conversation, message: String) {}
            }, object : ChatState() {})

            bank.removeIdle(later)

            assertThat(bank.find("1", "test")).isSameAs(conversation)
        }
    }
}
