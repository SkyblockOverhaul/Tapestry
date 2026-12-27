package net.sbo.tapestry.io

import java.net.URI
import java.net.http.HttpClient
import java.net.http.HttpRequest
import java.net.http.HttpResponse
import java.time.Duration
import java.util.concurrent.CompletableFuture
import java.util.concurrent.TimeUnit

/** Downloads for the emotes of Twitch and the covers on Linux. */
internal object Web {
    val TIMEOUT: Duration = Duration.ofSeconds(15)

    /** First used off the client thread, because creating it is slow. */
    val client: HttpClient by lazy { HttpClient.newBuilder().connectTimeout(TIMEOUT).build() }

    fun bytes(link: String): CompletableFuture<HttpResponse<ByteArray>> = send(link, HttpResponse.BodyHandlers.ofByteArray())

    /** Waits for the answer, so never call it on the client thread. */
    fun text(link: String): HttpResponse<String> = send(link, HttpResponse.BodyHandlers.ofString()).join()

    private fun <T> send(link: String, handler: HttpResponse.BodyHandler<T>) =
        client.sendAsync(HttpRequest.newBuilder(URI.create(link)).build(), handler).orTimeout(TIMEOUT.seconds, TimeUnit.SECONDS)
}
