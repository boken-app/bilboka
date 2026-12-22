package bilboka.messagebot.commands.common

/** Kommando som bare er for registrerte brukere. */
internal abstract class CarBookCommand : ChatCommand() {
    override val requiresUser = true
}
