package bilboka.messagebot.commands.common

val ODOMETER_REGEX = Regex("([0-9]{5,7})(?:\\s?(?:km|mi))?|(\\d+)\\s?(?:km|mi)", RegexOption.IGNORE_CASE)
val NUMBER_REGEX = Regex("(\\d+(?:[.,]\\d{1,2})?)", RegexOption.IGNORE_CASE)
val VOLUME_REGEX = Regex("${NUMBER_REGEX.pattern}\\s?l", RegexOption.IGNORE_CASE)
val COST_REGEX = Regex("${NUMBER_REGEX.pattern}\\s?(kr|nok)(?:[^/]|$)", RegexOption.IGNORE_CASE)
val COST_PER_AMOUNT_REGEX = Regex("${NUMBER_REGEX.pattern}\\s?kr/l", RegexOption.IGNORE_CASE)
val VEHICLE_REGEX = Regex("([\\wæøå]+([\\s-]+?[\\wæøå]+)?)", RegexOption.IGNORE_CASE)

private const val WORD_CHAR = "[\\wæøåÆØÅ]"

/** Starten av et ord: ikke rett etter en bokstav eller et siffer. Javas \\b regner ikke æøå som bokstaver. */
const val WORD_START = "(?<!$WORD_CHAR)"

/** Slutten av et ord: ikke rett før en bokstav eller et siffer. */
const val WORD_END = "(?!$WORD_CHAR)"

/** Matcher et av [words] som hele ord, hvor som helst i meldingen. */
fun keywords(vararg words: String): Regex {
    return Regex(
        words.joinToString("|", prefix = "$WORD_START(?:", postfix = ")$WORD_END") { Regex.escape(it) },
        RegexOption.IGNORE_CASE
    )
}

private val ODOMETER_UNIT_REGEX = Regex("\\s*(?:km|mi)\\s*$", RegexOption.IGNORE_CASE)

/** Tolker kilometerstand med eller uten enhet, f.eks. "45677" eller "45677 km". */
fun String.toOdometer(): Int = replace(ODOMETER_UNIT_REGEX, "").trim().toInt()

fun Regex.findGroup(str: String, group: Int): String? {
    return find(str)?.groupValues?.get(group)
}
