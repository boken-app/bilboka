package bilboka.messagebot.commands

import bilboka.core.book.Book
import bilboka.core.user.UserService
import bilboka.core.vehicle.VehicleService
import bilboka.messagebot.Conversation
import bilboka.messagebot.commands.common.*
import bilboka.messagebot.formatAsDate
import bilboka.messagebot.orUkjent
import java.time.LocalDateTime

internal class ServiceAdder(
    private val vehicleService: VehicleService,
    private val book: Book,
    userService: UserService
) : CarBookCommand(userService), Undoable<Int> {
    private val matcher = Regex(
        "$WORD_START(service)\\s+${VEHICLE_REGEX.pattern}",
        RegexOption.IGNORE_CASE
    )

    override fun isMatch(message: String): Boolean {
        return matcher.containsMatchIn(message)
    }

    override fun execute(conversation: Conversation, message: String) {
        conversation.withdrawClaim<State>(this)?.apply {
            if (odometer.wasJustQueried) {
                saveOdometerIfKnown(message)
            }
            this.complete()?.let {
                val vehicle = vehicleService.getVehicleById(vehicleId)
                book.addService(
                    vehicle,
                    LocalDateTime.now(),
                    odometer.takeIf { !it.isUnknown }?.content as Int?,
                    conversation.user,
                    conversation.getSource()
                ).let {
                    conversation.setUndoable(this@ServiceAdder, it.id.value)
                    conversation.sendReply("Registrert service: ${it.dateTime.formatAsDate()} ved ${it.odometer.orUkjent()} ${vehicle.odometerUnit}")
                }
            }
        } ?: queryForOdometer(message, conversation)
    }

    private fun State.saveOdometerIfKnown(message: String) {
        if (message.saysUnknown()) {
            odometer.isUnknown = true
        } else {
            with(StringMatchExtractor(message)) {
                extract(ODOMETER_REGEX) { it.toOdometer() }
                    .also { odometer.content = it }
            }
        }
        odometer.wasJustQueried = false
    }

    private fun queryForOdometer(
        message: String,
        conversation: Conversation
    ) {
        val values = matcher.find(message)!!.groupValues
        val vehicleName = values[2]

        val vehicle = vehicleService.getVehicle(vehicleName)

        with(State(vehicle.id.value)) {
            odometer.wasJustQueried = true
            conversation.claim(this@ServiceAdder, this)
            conversation.sendReply(odometer.query)
        }
    }

    class State(
        val vehicleId: Int
    ) : ChatState() {
        val odometer = QueryableDataItem("Kilometerstand? 🔢", mayBeUnknown = true)

        fun complete(): State? {
            if (odometer.isMissing() && !odometer.isUnknown) {
                return null
            }
            return this
        }
    }

    override fun undo(item: Int) {
        book.deleteEntry(item)
    }
}
