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

    /** En tilfeldig gif, eller null om Giphy ikke fant noen. */
    fun randomGif(): Gif? {
        val url = properties.randomUrl.toHttpUrl().newBuilder()
            .addQueryParameter("api_key", properties.apiKey)
            .addQueryParameter("rating", properties.rating)
            .build()

        client.newCall(Request.Builder().url(url).build()).execute().use { response ->
            if (!response.isSuccessful) {
                throw GiphyFeiletException("Feilrespons fra Giphy (${response.code})")
            }
            return gifFrom(mapper.readTree(response.body.string()))
                .also { if (it == null) logger.warn("Fikk ingen gif fra Giphy") }
        }
    }

    /** Uten treff er "data" en tom liste i stedet for et objekt. Den nedskalerte versjonen er under 2 MB. */
    private fun gifFrom(body: JsonNode): Gif? {
        val data = body.path("data")
        val images = data.path("images")
        val url = firstText(images.path("downsized").path("url"), images.path("original").path("url"))
            ?: return null
        return Gif(
            url = url,
            username = firstText(data.path("username"), data.path("user").path("username")),
            source = firstText(data.path("source_tld")),
        )
    }

    private fun firstText(vararg nodes: JsonNode): String? =
        nodes.firstOrNull { it.isString && it.asString().isNotBlank() }?.asString()
}

/**
 * @property username Giphy-brukeren som la ut gif-en, om den er kjent.
 * @property source domenet gif-en opprinnelig kom fra, f.eks. "www.reddit.com", om det er kjent.
 */
data class Gif(val url: String, val username: String?, val source: String?)

class GiphyFeiletException(message: String) : RuntimeException(message)
