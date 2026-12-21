package bilboka.messagebot

import bilboka.messagebot.commands.*
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.Arguments
import org.junit.jupiter.params.provider.Arguments.arguments
import org.junit.jupiter.params.provider.MethodSource
import java.util.stream.Stream
import kotlin.reflect.KClass

/** Hvilken kommando en melding går til, når ingen dialog pågår. */
class CommandRoutingTest : AbstractMessageBotTest() {

    @ParameterizedTest(name = "\"{0}\" -> {1}")
    @MethodSource("routes")
    fun routesToExpectedCommand(message: String, expected: KClass<*>?) {
        val command = messagebot.commandFor(message, registeredUser)
        if (expected == null) assertThat(command).isNull() else assertThat(command).isInstanceOf(expected.java)
    }

    @ParameterizedTest(name = "\"{0}\"")
    @MethodSource("unregisteredRoutes")
    fun unregisteredUserOnlyReachesGeneralCommands(message: String, expected: KClass<*>?) {
        val command = messagebot.commandFor(message, null)
        if (expected == null) assertThat(command).isNull() else assertThat(command).isInstanceOf(expected.java)
    }

    companion object {
        @JvmStatic
        fun routes(): Stream<Arguments> = Stream.of(
            arguments("Drivstoff xc70 12345 30l 300kr", FuelEntryAdder::class),
            arguments("tnk", FuelEntryAdder::class),
            arguments("Hei drivstoff XC 70 1234 km 30,44 l 608,80 kr", FuelEntryAdder::class),
            arguments("Bytt bremseklosser xc70 12345", MaintenanceAdder::class),
            arguments("vedlikehold", MaintenanceItems::class),
            arguments("siste xc70", LastEntryGetter::class),
            arguments("siste bremseklosser xc70", LastEntryGetter::class),
            arguments("statistikk", FuelPriceStatistics::class),
            arguments("hei", SmallTalk::class),
            arguments("hjelp", Helper::class),
            arguments("random gif", RandomGif::class),
            arguments("Random GIF", RandomGif::class),
            arguments("gif me", RandomGif::class),
            arguments("info xc70", VehicleInfo::class),
            arguments("autosys-data xc70", VehicleInfoAutosys::class),
            arguments("autosys-dekkogfelg xc70", VehicleInfoDekkOgFelg::class),
            arguments("autosys-dimensjon-og-vekt xc70", VehicleInfoDimensjoner::class),
            arguments("estimat xc70 12345", TankEstimate::class),
            arguments("rapport xc70", ReportGetter::class),
            arguments("rapport 2023 xc70", ReportGetter::class),
            arguments("turrapport xc70", ReportGetter::class),
            arguments("brukerinfo", UserInfo::class),
            arguments("registrer", RegisterUser::class),
            arguments("angre", UndoLast::class),
            arguments("start tur xc70 12345", TripStarter::class),
            arguments("aktiv tur xc70", TripInfo::class),
            arguments("avslutt tur xc70 12345", TripEnder::class),
            arguments("eu xc70", PKKChecker::class),
            arguments("oppdater-eu-fra-autosys xc70", PKKUpdater::class),
            arguments("service xc70", ServiceAdder::class),
            // Ord som inneholder et nøkkelord, skal ikke trigge kommandoen
            arguments("drivstoffpriser", FuelPriceStatistics::class),
            arguments("tankestimat xc70 12345", TankEstimate::class),
            arguments("vedlikeholdsrapport xc70", ReportGetter::class),
            arguments("registreringsnummer", null),
            arguments("feilfri", null),
            // Flere nøkkelord i samme melding
            arguments("priser diesel", FuelPriceStatistics::class),
            arguments("tank estimat xc70 12345", TankEstimate::class),
            arguments("rapport siste år xc70", ReportGetter::class),
            // Æ, ø og å er bokstaver
            arguments("Ny bremseklosser på xc70", MaintenanceAdder::class),
            arguments("nyåpnet", null),
        )

        @JvmStatic
        fun unregisteredRoutes(): Stream<Arguments> = Stream.of(
            arguments("Drivstoff xc70 12345 30l 300kr", null),
            arguments("hei", SmallTalk::class),
            arguments("hjelp", Helper::class),
            arguments("random gif", RandomGif::class),
            arguments("registrer", RegisterUser::class),
        )
    }
}
