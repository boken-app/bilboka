package bilboka.messagebot.commands.common

/** Kommando som alle kan bruke, også uregistrerte. */
internal abstract class GeneralChatCommand : ChatCommand() {
    override val requiresUser = false
}
