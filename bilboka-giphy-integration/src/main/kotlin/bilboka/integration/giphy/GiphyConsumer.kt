package bilboka.integration.giphy

import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import org.slf4j.LoggerFactory
import org.springframework.stereotype.Component
import tools.jackson.databind.JsonNode
import tools.jackson.module.kotlin.jacksonObjectMapper

@Component
class GiphyConsumer(
    private val properties: GiphyProperties,
) {
    private val logger = LoggerFactory.getLogger(javaClass)
    private val mapper = jacksonObjectMapper()

    private val client = OkHttpClient.Builder()
        .callTimeout(properties.timeout)
        .build()

    fun isConfigured(): Boolean = properties.apiKey.isNotBlank()

    /** URL til en tilfeldig gif, eller null om Giphy ikke fant noen. */
    fun randomGifUrl(): String? {
        val url = properties.randomUrl.toHttpUrl().newBuilder()
            .addQueryParameter("api_key", properties.apiKey)
            .addQueryParameter("rating", properties.rating)
            .build()

        client.newCall(Request.Builder().url(url).build()).execute().use { response ->
            if (!response.isSuccessful) {
                throw GiphyFeiletException("Feilrespons fra Giphy (${response.code})")
            }
            return gifUrlFrom(mapper.readTree(response.body.string()))
                .also { if (it == null) logger.warn("Fikk ingen gif fra Giphy") }
        }
    }

    /** Uten treff er "data" en tom liste i stedet for et objekt. Den nedskalerte versjonen er under 2 MB. */
    private fun gifUrlFrom(body: JsonNode): String? {
        val images = body.path("data").path("images")
        return sequenceOf("downsized", "original")
            .map { images.path(it).path("url") }
            .firstOrNull { it.isString && it.asString().isNotBlank() }
            ?.asString()
    }
}

class GiphyFeiletException(message: String) : RuntimeException(message)
