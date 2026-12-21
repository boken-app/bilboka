package bilboka.messagebot

import bilboka.core.ImpossibleBilbokaActionException
import bilboka.core.trips.TripService
import bilboka.core.book.Book
import bilboka.core.user.UserService
import bilboka.core.vehicle.VehicleNotFoundException
import bilboka.core.vehicle.PKKService
import bilboka.core.vehicle.VehicleService
import bilboka.messagebot.commands.*
import bilboka.messagebot.commands.common.ChatCommand
import org.jetbrains.exposed.v1.jdbc.transactions.transaction
import org.slf4j.LoggerFactory
import org.springframework.stereotype.Component
import java.sql.Connection

internal const val FALLBACK_MESSAGE =
    "Forstod ikke helt hva du mente. Prøv igjen eller skriv 'hjelp' om du trenger informasjon."

@Component
class MessageBot(
    private val botMessenger: BotMessenger,
    vehicleService: VehicleService,
    private val userService: UserService,
    tripService: TripService,
    book: Book,
    pkkService: PKKService,
) {

    private val logger = LoggerFactory.getLogger(javaClass)

    /** Den første kommandoen som matcher en melding, vinner, så rekkefølgen betyr noe. */
    private val commands: List<ChatCommand> = listOf(
            MaintenanceItems(book, userService),
            MaintenanceAdder(book, vehicleService, userService),
            FuelPriceStatistics(book, userService), // før FuelEntryAdder: "priser diesel"
            TankEstimate(vehicleService, userService), // før FuelEntryAdder: "tank estimat"
            FuelEntryAdder(book, vehicleService, userService),
            ReportGetter(book, vehicleService, tripService, userService), // før LastEntryGetter: "rapport siste år"
            LastEntryGetter(book, vehicleService, userService),
            SmallTalk(),
            Helper(),
            VehicleInfo(vehicleService, userService),
            VehicleInfoAutosys(vehicleService, userService),
            VehicleInfoDekkOgFelg(vehicleService, userService),
            VehicleInfoDimensjoner(vehicleService, userService),
            UserInfo(),
            RegisterUser(userService),
            UndoLast(userService),
            TripStarter(vehicleService, tripService, userService),
            TripInfo(vehicleService, tripService, userService),
            TripEnder(vehicleService, tripService, userService),
            PKKChecker(vehicleService, userService),
            PKKUpdater(vehicleService, pkkService, book, userService),
            ServiceAdder(vehicleService, book, userService),
        )

    fun processMessage(message: String, senderID: String) {
        logger.debug("[meldingslogg] Mottok melding '$message'")
        try {
            val conversation = findConversationOrInitiateNew(senderID)
            conversation.validate(message)
            runInTransaction(message, conversation)
            conversation.sendPendingReplies()
        } catch (e: StopRepeatingYourselfException) {
            sendErrorReply(
                "Nå sendte du det samme to ganger. 🧐 Om det var meningen, send på nytt etter 10 sekunder.",
                senderID
            )
        } catch (e: VehicleNotFoundException) {
            sendErrorReply("\uD83D\uDC40 Kjenner ikke til bil ${e.vehicleName}", senderID)
        } catch (e: ImpossibleChatActionException) {
            sendErrorReply("🤖 Gikk ikke! ${e.message}", senderID)
        } catch (e: ImpossibleBilbokaActionException) {
            sendErrorReply("Gikk ikke! ${e.message}", senderID)
        } catch (e: Exception) {
            logger.error("Feil ved prosessering av melding '$message'", e)
            sendErrorReply("Det skjedde noe feil. 😵 (${e.message})", senderID)
        }
    }

    private fun runInTransaction(message: String, conversation: Conversation) {
        try {
            transaction(transactionIsolation = Connection.TRANSACTION_SERIALIZABLE) {
                maxAttempts = 1 // Kommandoene endrer samtalen underveis, så de kan ikke kjøres på nytt
                conversation.user = userService.findUserByRegistration(conversation.getSource(), conversation.senderID)
                runCommands(message, conversation)
            }
        } catch (e: Exception) {
            // Samtalen kan ha svar eller angre-handling for noe som ikke ble lagret. Neste melding starter en ny.
            ConversationBank.remove(conversation)
            throw e
        }
    }

    private fun sendErrorReply(message: String, senderID: String) {
        try {
            botMessenger.sendMessage(message, senderID)
        } catch (e: Exception) {
            logger.error("Klarte ikke å sende feilmelding til $senderID", e)
        }
    }

    /** En pågående dialog får meldingen. Ellers går den til den første kommandoen som matcher. */
    private fun runCommands(message: String, conversation: Conversation) {
        val command = conversation.claimingCommand() ?: commandFor(message, conversation.senderID)
        if (command == null) {
            logger.debug("Matchet ingen chatregel")
            // TODO prøve å legge til som kommentar
            conversation.sendPlainReply(FALLBACK_MESSAGE)
            return
        }

        logger.debug("Matchet chatregel: ${command.javaClass.name}")
        if (command !is UndoLast) {
            conversation.resetUndoable()
        }
        command.execute(conversation, message)
    }

    internal fun commandFor(message: String, senderID: String): ChatCommand? {
        return commands.firstOrNull { it.isMatch(message) && it.byValidUser(senderID) }
    }

    private fun ChatCommand.byValidUser(senderID: String): Boolean {
        return this.validUser(botMessenger.sourceID, senderID)
            .also { if (!it) logger.warn("Uregistrert bruker $senderID fra ${botMessenger.sourceID} prøver å gjøre bilbok-ting") }
    }

    private fun findConversationOrInitiateNew(senderID: String): Conversation {
        logger.debug("${ConversationBank.size()} aktive samtaler")
        return ConversationBank.find(senderID, botMessenger.sourceID)
            ?: ConversationBank.initiate(
                Conversation(
                    senderID = senderID,
                    botMessenger = botMessenger
                ).also { logger.debug("Startet ny samtale med ${it.senderID}") }
            )
    }

    fun reset() {
        ConversationBank.reset()
    }

    private object ConversationBank {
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

        private fun key(sender: String, sourceID: String): String {
            return "$sourceID-$sender"
        }

        fun reset() {
            conversations.clear()
        }

        fun size(): Int {
            return conversations.size
        }
    }

}
