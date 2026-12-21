package bilboka.messagebot

import io.mockk.every
import io.mockk.verify
import org.junit.jupiter.api.Test

class RandomGifTest : AbstractMessageBotTest() {

    @Test
    fun randomGif_sendsGifFromGiphy() {
        every { giphyConsumer.isConfigured() } returns true
        every { giphyConsumer.randomGifUrl() } returns "https://giphy.test/gif.gif"

        messagebot.processMessage("random gif", unregisteredSenderID)

        verify { botMessenger.sendImage("https://giphy.test/gif.gif", unregisteredSenderID) }
    }

    @Test
    fun randomGif_noGifFound_sendsMessage() {
        every { giphyConsumer.isConfigured() } returns true
        every { giphyConsumer.randomGifUrl() } returns null

        messagebot.processMessage("random gif", registeredSenderID)

        verifySentMessage("Fant ingen gif 😐")
        verify(exactly = 0) { botMessenger.sendImage(any(), any()) }
    }

    @Test
    fun randomGif_giphyFails_sendsMessage() {
        every { giphyConsumer.isConfigured() } returns true
        every { giphyConsumer.randomGifUrl() } throws RuntimeException("Giphy er nede")

        messagebot.processMessage("random gif", registeredSenderID)

        verifySentMessage("Fant ingen gif 😐")
    }

    @Test
    fun randomGif_notConfigured_saysSoWithoutCallingGiphy() {
        every { giphyConsumer.isConfigured() } returns false

        messagebot.processMessage("random gif", registeredSenderID)

        verifySentMessage("Gif-er er ikke satt opp her 🤷")
        verify(exactly = 0) { giphyConsumer.randomGifUrl() }
    }
}
