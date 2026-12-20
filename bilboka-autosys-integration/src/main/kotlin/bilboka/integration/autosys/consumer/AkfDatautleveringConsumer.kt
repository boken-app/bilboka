package bilboka.integration.autosys.consumer

import bilboka.integration.autosys.AutosysProperties
import bilboka.integration.autosys.dto.AutosysKjoretoyResponseDto
import okhttp3.OkHttpClient
import okhttp3.Request
import org.slf4j.LoggerFactory
import org.springframework.stereotype.Component
import tools.jackson.databind.DeserializationFeature
import tools.jackson.module.kotlin.jacksonMapperBuilder
import java.io.IOException

@Component
class AkfDatautleveringConsumer(
    private val properties: AutosysProperties,
) {
    private val logger = LoggerFactory.getLogger(javaClass)

    // Jackson 3 har java.time-støtte innebygd
    private val mapper = jacksonMapperBuilder()
        .disable(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES)
        .build()

    private val client = OkHttpClient.Builder()
        .callTimeout(properties.timeout)
        .build()

    fun hentKjoretoydata(kjennemerke: String): AutosysKjoretoyResponseDto {
        return try {
            kallAutosys(kjennemerke)
        } catch (e: IOException) {
            throw KjoretoydataFeiletException("Fikk ikke svar fra Autosys", e)
        }
    }

    private fun kallAutosys(kjennemerke: String): AutosysKjoretoyResponseDto {
        client.newCall(
            Request.Builder()
                .url("${properties.akfDatautleveringUrl}?kjennemerke=$kjennemerke")
                .header("SVV-Authorization", "Apikey ${properties.apiKey}")
                .build()
        ).execute().use { response ->
            if (response.isSuccessful) {
                if (response.code == 204) {
                    throw KjoretoydataIngenTreffException("Ingen treff i Autosys på $kjennemerke")
                }
                logger.info("Hentet kjøretøydata for $kjennemerke")
                return response.body.string()
                    .takeIf { it.isNotBlank() }
                    ?.let { mapper.readValue(it, AutosysKjoretoyResponseDto::class.java) }
                    ?.also { logResponse(it) }
                    ?: throw KjoretoydataFeiletException("Fikk svar men der var det ingen data")
            } else {
                val errorBody = response.body.string() // Kan bare leses én gang
                logger.error(
                    String.format(
                        "Hent kjøretøydata for $kjennemerke gikk ikke ok. Status: %s - %s",
                        response.code,
                        errorBody
                    )
                )
                throw KjoretoydataFeiletException(
                    "Feilrespons fra kjøretøydata (${response.code}). $errorBody"
                )
            }
        }
    }

    private fun logResponse(kjoretoyResponseDto: AutosysKjoretoyResponseDto) {
        logger.info("Kall til AKF Datautlevering ga ${kjoretoyResponseDto.kjoretoydataListe.size} treff")
    }
}

class KjoretoydataFeiletException(message: String? = null, cause: Throwable? = null) : RuntimeException(message, cause)
class KjoretoydataIngenTreffException(message: String? = null) : RuntimeException(message)
