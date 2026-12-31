package bilboka.messagebot.commands

import bilboka.core.trips.TripService
import bilboka.core.trips.domain.Trip
import bilboka.core.vehicle.VehicleService
import bilboka.core.vehicle.domain.Vehicle
import bilboka.messagebot.Conversation
import bilboka.messagebot.commands.common.*
import bilboka.messagebot.format
import bilboka.messagebot.formatShort

internal class TripEnder(
    private val vehicleService: VehicleService,
    private val tripService: TripService
) : CarBookCommand() {
    private val endTripMatcher = keywords("avslutt tur", "stopp tur")

    override fun isMatch(message: String): Boolean {
        return endTripMatcher.containsMatchIn(message)
    }

    override fun execute(conversation: Conversation, message: String) {
        val state = conversation.withdrawClaim<State>(this)?.apply {
            recordProvidedData(message) {
                when (this) {
                    State.TripStartDataTypes.VEHICLE ->
                        VEHICLE_REGEX.find(message)
                            ?.let { vehicleService.getVehicle(it.value).id.value }

                    State.TripStartDataTypes.ODOMETER -> message.toOdometer()
                }
            }
        } ?: firstAttempt(message)

        state.complete()?.apply {
            val vehicle = vehicleService.getVehicleById(state.vehicle.content as Int)
            val odometer = state.odometer.content as Int
            val endedTrip = tripService.endCurrentTrip(vehicle, odometer, conversation.user)
            conversation.replyWithTripStats(vehicle, endedTrip)

        } ?: askForNext(conversation, state)
    }

    private fun Conversation.replyWithTripStats(vehicle: Vehicle, endedTrip: Trip?) {
        endedTrip?.let { tripService.getSummary(it) }?.apply {
            sendReply(
                "🏁 Avsluttet tur '$name'. " +
                        "Kjørt $distanceInKilometers km og brukt ca. ${liters?.formatShort() ?: "(ukjent)"} liter drivstoff " +
                        "(${litersPer10Km?.format() ?: "(ukjent)"} l/mil)." +
                        (fuelCostNOK?.let { " Beregnet kostnad: ${it.formatShort()} kr." } ?: "") +
                        (if (isExtrapolated) " Tallene er delvis anslått ut fra fyllinger før eller etter turen." else "")
            )
        } ?: sendReply("Ingen tur å avslutte for ${vehicle.name}")
    }

    private fun firstAttempt(message: String): State {
        return State().apply {
            with(StringMatchExtractor(message)) {
                extract(endTripMatcher) {}
                extract(ODOMETER_REGEX) { it.toOdometer() }
                    .also { odometer.content = it }
                extract(VEHICLE_REGEX) { vehicleService.findVehicle(it)?.id?.value }
                    .also { vehicle.content = it }
            }
        }
    }

    class State : DataCollectingChatState<State.TripStartDataTypes>() {
        enum class TripStartDataTypes { VEHICLE, ODOMETER }

        override val collectedData = linkedMapOf(
            Pair(TripStartDataTypes.VEHICLE, QueryableDataItem("Hvilken bil? \uD83D\uDE97")),
            Pair(TripStartDataTypes.ODOMETER, QueryableDataItem("Kilometerstand? 🔢")),
        )
        val vehicle = collectedData[TripStartDataTypes.VEHICLE]!!
        val odometer = collectedData[TripStartDataTypes.ODOMETER]!!

        override fun complete(): State? {
            if (vehicle.isMissing() || odometer.isMissing()) {
                return null
            }
            return this
        }
    }
}

