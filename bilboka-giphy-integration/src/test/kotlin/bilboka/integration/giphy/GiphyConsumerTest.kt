package bilboka.integration.giphy

import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.assertj.core.api.Assertions.assertThat
import org.assertj.core.api.Assertions.assertThatThrownBy
import org.junit.jupiter.api.AfterAll
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
internal class GiphyConsumerTest {

    private lateinit var mockBackEnd: MockWebServer
    private lateinit var giphyConsumer: GiphyConsumer

    @BeforeAll
    fun setUp() {
        mockBackEnd = MockWebServer()
        mockBackEnd.start()
    }

    @AfterAll
    fun tearDown() {
        mockBackEnd.shutdown()
    }

    @BeforeEach
    fun initialize() {
        giphyConsumer = GiphyConsumer(
            GiphyProperties(apiKey = "testKey", randomUrl = mockBackEnd.url("/v1/gifs/random").toString())
        )
    }

    @Test
    fun randomGif_sendsKeyAndRating_returnsDownsizedUrl() {
        mockBackEnd.enqueue(
            jsonResponse(
                """{"data": {"id": "abc", "images": {
                    "original": {"url": "https://giphy.test/original.gif"},
                    "downsized": {"url": "https://giphy.test/downsized.gif"}
                }}, "meta": {"status": 200}}"""
            )
        )

        val url = giphyConsumer.randomGif()?.url

        val request = mockBackEnd.takeRequest()
        assertThat(request.method).isEqualTo("GET")
        assertThat(request.requestUrl?.queryParameter("api_key")).isEqualTo("testKey")
        assertThat(request.requestUrl?.queryParameter("rating")).isEqualTo("g")
        assertThat(url).isEqualTo("https://giphy.test/downsized.gif")
    }

    @Test
    fun randomGif_withUploader_returnsUsernameAndSource() {
        mockBackEnd.enqueue(
            jsonResponse(
                """{"data": {"username": "bilfan", "source_tld": "www.reddit.com",
                    "images": {"original": {"url": "https://giphy.test/original.gif"}}}}"""
            )
        )

        assertThat(giphyConsumer.randomGif())
            .isEqualTo(Gif("https://giphy.test/original.gif", username = "bilfan", source = "www.reddit.com"))
    }

    @Test
    fun randomGif_blankUploaderAndSource_areNull() {
        mockBackEnd.enqueue(
            jsonResponse(
                """{"data": {"username": "", "source_tld": "",
                    "images": {"original": {"url": "https://giphy.test/original.gif"}}}}"""
            )
        )

        val gif = giphyConsumer.randomGif()
        assertThat(gif?.username).isNull()
        assertThat(gif?.source).isNull()
    }

    @Test
    fun randomGif_withoutDownsized_returnsOriginalUrl() {
        mockBackEnd.enqueue(
            jsonResponse("""{"data": {"images": {"original": {"url": "https://giphy.test/original.gif"}}}}""")
        )

        assertThat(giphyConsumer.randomGif()?.url).isEqualTo("https://giphy.test/original.gif")
    }

    @Test
    fun randomGif_noHits_returnsNull() {
        mockBackEnd.enqueue(jsonResponse("""{"data": [], "meta": {"status": 200}}"""))

        assertThat(giphyConsumer.randomGif()?.url).isNull()
    }

    @Test
    fun randomGif_errorResponse_throws() {
        mockBackEnd.enqueue(MockResponse().setResponseCode(403))

        assertThatThrownBy { giphyConsumer.randomGif() }.isInstanceOf(GiphyFeiletException::class.java)
    }

    @Test
    fun isConfigured_dependsOnApiKey() {
        assertThat(giphyConsumer.isConfigured()).isTrue()
        assertThat(GiphyConsumer(GiphyProperties()).isConfigured()).isFalse()
    }

    private fun jsonResponse(body: String) =
        MockResponse().setBody(body).addHeader("Content-Type", "application/json")
}
