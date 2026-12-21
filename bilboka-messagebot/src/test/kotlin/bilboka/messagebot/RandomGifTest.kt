package bilboka.messagebot

import bilboka.integration.giphy.Gif
import io.mockk.every
import io.mockk.verify
import io.mockk.verifyOrder
import org.junit.jupiter.api.Test

class RandomGifTest : AbstractMessageBotTest() {

    @Test
    fun randomGif_unregisteredUser_sendsGifWithAttribution() {
        every { giphyConsumer.isConfigured() } returns true
        every { giphyConsumer.randomGif() } returns Gif("https://giphy.test/gif.gif", username = "bilfan", source = "www.reddit.com")

        messagebot.processMessage("random gif", unregisteredSenderID)

        verifyOrder {
            botMessenger.sendImage("https://giphy.test/gif.gif", unregisteredSenderID)
            botMessenger.sendMessage("Powered by GIPHY · av @bilfan", unregisteredSenderID)
        }
    }

    @Test
    fun randomGif_registeredUser_sendsGifWithoutAttribution() {
        every { giphyConsumer.isConfigured() } returns true
        every { giphyConsumer.randomGif() } returns Gif("https://giphy.test/gif.gif", username = "bilfan", source = "www.reddit.com")

        messagebot.processMessage("random gif", registeredSenderID)

        verify { botMessenger.sendImage("https://giphy.test/gif.gif", registeredSenderID) }
        verify(exactly = 0) { botMessenger.sendMessage(any(), registeredSenderID) }
    }

    @Test
    fun randomGif_unregisteredUserNoGifFound_sendsOnlyFallback() {
        every { giphyConsumer.isConfigured() } returns true
        every { giphyConsumer.randomGif() } returns null

        messagebot.processMessage("random gif", unregisteredSenderID)

        verify { botMessenger.sendMessage("Fant ingen gif 😐", unregisteredSenderID) }
        verify(exactly = 0) { botMessenger.sendMessage(match { it.startsWith("Powered by GIPHY") }, any()) }
    }

    @Test
    fun randomGif_noGifFound_sendsMessage() {
        every { giphyConsumer.isConfigured() } returns true
        every { giphyConsumer.randomGif() } returns null

        messagebot.processMessage("random gif", registeredSenderID)

        verifySentMessage("Fant ingen gif 😐")
        verify(exactly = 0) { botMessenger.sendImage(any(), any()) }
    }

    @Test
    fun randomGif_giphyFails_sendsMessage() {
        every { giphyConsumer.isConfigured() } returns true
        every { giphyConsumer.randomGif() } throws RuntimeException("Giphy er nede")

        messagebot.processMessage("random gif", registeredSenderID)

        verifySentMessage("Fant ingen gif 😐")
    }

    @Test
    fun randomGif_notConfigured_saysSoWithoutCallingGiphy() {
        every { giphyConsumer.isConfigured() } returns false

        messagebot.processMessage("random gif", registeredSenderID)

        verifySentMessage("Gif-er er ikke satt opp her 🤷")
        verify(exactly = 0) { giphyConsumer.randomGif() }
    }

    @Test
    fun randomGif_unknownUploader_creditsSource() {
        every { giphyConsumer.isConfigured() } returns true
        every { giphyConsumer.randomGif() } returns Gif("https://giphy.test/gif.gif", username = null, source = "www.reddit.com")

        messagebot.processMessage("random gif", unregisteredSenderID)

        verify { botMessenger.sendMessage("Powered by GIPHY · fra www.reddit.com", unregisteredSenderID) }
    }

    @Test
    fun randomGif_unknownUploaderAndSource_onlyPoweredBy() {
        every { giphyConsumer.isConfigured() } returns true
        every { giphyConsumer.randomGif() } returns Gif("https://giphy.test/gif.gif", username = null, source = null)

        messagebot.processMessage("random gif", unregisteredSenderID)

        verify { botMessenger.sendMessage("Powered by GIPHY", unregisteredSenderID) }
    }
}
