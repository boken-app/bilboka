package bilboka.messenger.service

import bilboka.messenger.dto.FacebookEntry
import bilboka.messenger.dto.MessageReceived
import bilboka.messenger.dto.MessagingReceived
import bilboka.messenger.dto.PostbackReceived
import io.mockk.every
import io.mockk.mockk
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.Timeout
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.CountDownLatch

@Timeout(30)
internal class IncomingMessageQueueTest {
    private val handler = mockk<FacebookMessageHandler>()
    private val queue = IncomingMessageQueue(handler)
    private val handled = CopyOnWriteArrayList<FacebookEntry>()

    @BeforeEach
    fun start() {
        every { handler.handleMessage(any()) } answers { handled.add(firstArg()) }
        queue.start()
    }

    @AfterEach
    fun stop() {
        queue.stop()
    }

    @Test
    fun enqueue_doesNotWaitForProcessing() {
        val release = blockHandler()

        assertThat(queue.enqueue(message("1"))).isTrue()
        assertThat(handled).isEmpty()

        release.countDown()
        queue.stop()
        assertThat(handled).hasSize(1)
    }

    @Test
    fun stop_processesQueuedMessagesInOrder() {
        val messages = (1..50).map { message("$it") }
        messages.forEach { queue.enqueue(it) }

        queue.stop()

        assertThat(handled).containsExactlyElementsOf(messages)
    }

    @Test
    fun failingMessage_doesNotStopTheNext() {
        every { handler.handleMessage(message("1")) } throws IllegalArgumentException("feil")
        every { handler.handleMessage(message("2")) } throws NotImplementedError("feil")

        (1..3).forEach { queue.enqueue(message("$it")) }
        queue.stop()

        assertThat(handled).containsExactly(message("3"))
    }

    @Test
    fun duplicates_areProcessedOnce() {
        listOf(message("1"), postback("2"), message("1"), postback("2"))
            .forEach { assertThat(queue.enqueue(it)).isTrue() }
        queue.stop()

        assertThat(handled).containsExactly(message("1"), postback("2"))
    }

    @Test
    fun messagesWithoutId_areNotTreatedAsDuplicates() {
        repeat(2) { queue.enqueue(message(null)) }
        queue.stop()

        assertThat(handled).hasSize(2)
    }

    @Test
    fun fullQueue_rejectsMessageWhichCanBeSentAgain() {
        val release = blockHandler()
        val rejected = (1..1000).map { message("$it") }.first { !queue.enqueue(it) }
        release.countDown()
        restart()

        assertThat(handled).doesNotContain(rejected)
        assertThat(queue.enqueue(rejected)).isTrue()
        queue.stop()
        assertThat(handled).contains(rejected)
    }

    @Test
    fun stoppedQueue_rejectsMessages() {
        queue.stop()

        assertThat(queue.enqueue(message("1"))).isFalse()
    }

    private fun restart() {
        queue.stop()
        queue.start()
    }

    private fun blockHandler(): CountDownLatch {
        val release = CountDownLatch(1)
        every { handler.handleMessage(any()) } answers {
            release.await()
            handled.add(firstArg())
        }
        return release
    }

    private fun message(id: String?) = entry(MessagingReceived(message = MessageReceived(mid = id, text = "Hei")))

    private fun postback(id: String) =
        entry(MessagingReceived(postback = PostbackReceived(mid = id, title = "Tittel", payload = "ja")))

    private fun entry(messaging: MessagingReceived) = FacebookEntry(id = "1", time = 1L, messaging = listOf(messaging))
}
