package bilboka.messenger.service

import bilboka.messenger.dto.FacebookEntry
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeoutOrNull
import org.slf4j.LoggerFactory
import org.springframework.context.SmartLifecycle
import org.springframework.stereotype.Component
import kotlin.time.Duration.Companion.seconds

/**
 * Kø for innkommende meldinger, så webhooken kan svare Facebook før meldingen er behandlet.
 *
 * Meldingene behandles én om gangen, i den rekkefølgen de kom. Dialogene med brukerne er avhengige av det, og
 * samtalene i MessageBot er ikke trådsikre.
 *
 * Køen ligger bare i minnet. Ved avslutning får den litt tid til å tømmes, men ved en krasj går innholdet tapt.
 */
@Component
class IncomingMessageQueue(
    private val messageHandler: FacebookMessageHandler
) : SmartLifecycle {
    private val logger = LoggerFactory.getLogger(javaClass)

    private val recentMessageIds = RecentIds(maxSize = 1000)
    private var queue = Channel<FacebookEntry>(CAPACITY)
    private var worker: Job? = null

    companion object {
        private const val CAPACITY = 100
        private val SHUTDOWN_TIMEOUT = 20.seconds // Heroku stopper prosessen etter 30 sekunder
    }

    /** Returnerer false hvis meldingen ikke ble tatt imot, og må sendes på nytt. */
    @Synchronized
    fun enqueue(entry: FacebookEntry): Boolean {
        val messageId = entry.messageId()
        if (messageId != null && messageId in recentMessageIds) {
            logger.debug("Duplikat! (id={})", messageId)
            return true
        }
        if (!queue.trySend(entry).isSuccess) {
            logger.error("Kunne ikke ta imot melding, køen er full eller stoppet")
            return false
        }
        messageId?.let { recentMessageIds.add(it) }
        return true
    }

    @Synchronized
    override fun start() {
        if (isRunning) return
        val newQueue = Channel<FacebookEntry>(CAPACITY)
        queue = newQueue
        worker = CoroutineScope(Dispatchers.IO).launch {
            for (entry in newQueue) {
                handle(entry)
            }
        }
    }

    override fun stop() {
        val stoppedWorker = synchronized(this) {
            queue.close()
            worker.also { worker = null }
        } ?: return

        runBlocking {
            withTimeoutOrNull(SHUTDOWN_TIMEOUT) { stoppedWorker.join() }
                ?: logger.error("Rakk ikke å behandle alle meldingene i køen før avslutning")
        }
        stoppedWorker.cancel()
    }

    @Synchronized
    override fun isRunning(): Boolean = worker != null

    /** Lavere fase enn webserveren, så køen startes før den og tømmes etter at den har sluttet å ta imot. */
    override fun getPhase(): Int = 0

    private fun handle(entry: FacebookEntry) {
        try {
            messageHandler.handleMessage(entry)
        } catch (e: Throwable) { // Også Error, ellers ville boten sluttet å svare til neste omstart
            logger.error("Feil ved behandling av melding", e)
        }
    }

    private fun FacebookEntry.messageId(): String? =
        messaging.firstOrNull()?.let { it.message?.mid ?: it.postback?.mid }

    private class RecentIds(private val maxSize: Int) {
        private val ids = LinkedHashSet<String>()

        operator fun contains(id: String) = id in ids

        fun add(id: String) {
            ids.add(id)
            if (ids.size > maxSize) ids.remove(ids.first())
        }
    }
}
