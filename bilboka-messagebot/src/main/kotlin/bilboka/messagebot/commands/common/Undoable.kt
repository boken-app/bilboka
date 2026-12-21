package bilboka.messagebot.commands.common

/** [T] bør være en ID, ikke en entitet, siden den lagres til neste melding. */
internal interface Undoable<in T : Any> {
    fun undo(item: T)
}
