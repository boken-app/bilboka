package bilboka.messagebot.commands

import bilboka.integration.giphy.Gif
import bilboka.integration.giphy.GiphyConsumer
import bilboka.messagebot.Conversation
import bilboka.messagebot.ImageReply
import bilboka.messagebot.commands.common.GeneralChatCommand

internal const val GIPHY_ATTRIBUTION = "Powered by GIPHY"

/**
 * Skjult kommando. Uregistrerte brukere får Giphys merking og hvem som la ut gif-en etter gif-en,
 * registrerte slipper foreløpig.
 */
internal class RandomGif(private val giphy: GiphyConsumer) : GeneralChatCommand() {

    override fun isMatch(message: String): Boolean {
        return message.trim().lowercase() in setOf("random gif", "gif me")
    }

    override fun execute(conversation: Conversation, message: String) {
        if (!giphy.isConfigured()) {
            conversation.sendReply("Gif-er er ikke satt opp her 🤷")
            return
        }
        val withCredit = conversation.user == null
        conversation.sendImage(fallbackMessage = "Fant ingen gif 😐") {
            giphy.randomGif()?.let { ImageReply(it.url, caption = if (withCredit) credit(it) else null) }
        }
    }

    /** F.eks. "Powered by GIPHY · av @bruker", eller kilden om Giphy ikke kjenner brukeren. */
    private fun credit(gif: Gif): String {
        val origin = gif.username?.let { "av @$it" } ?: gif.source?.let { "fra $it" }
        return listOfNotNull(GIPHY_ATTRIBUTION, origin).joinToString(" · ")
    }
}
