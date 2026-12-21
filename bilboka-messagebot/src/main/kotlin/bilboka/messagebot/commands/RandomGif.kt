package bilboka.messagebot.commands

import bilboka.integration.giphy.GiphyConsumer
import bilboka.messagebot.Conversation
import bilboka.messagebot.commands.common.GeneralChatCommand

internal const val GIPHY_ATTRIBUTION = "Powered by GIPHY"

/** Skjult kommando. Uregistrerte brukere får Giphys merking etter gif-en, registrerte slipper foreløpig. */
internal class RandomGif(private val giphy: GiphyConsumer) : GeneralChatCommand() {

    override fun isMatch(message: String): Boolean {
        return message.trim().lowercase() == "random gif"
    }

    override fun execute(conversation: Conversation, message: String) {
        if (!giphy.isConfigured()) {
            conversation.sendReply("Gif-er er ikke satt opp her 🤷")
            return
        }
        conversation.sendImage(
            fallbackMessage = "Fant ingen gif 😐",
            caption = GIPHY_ATTRIBUTION.takeIf { conversation.user == null },
        ) { giphy.randomGifUrl() }
    }
}
