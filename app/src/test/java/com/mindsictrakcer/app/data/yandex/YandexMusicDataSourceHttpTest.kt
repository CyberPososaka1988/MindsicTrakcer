package com.mindsictrakcer.app.data.yandex

import java.io.BufferedReader
import java.io.Closeable
import java.io.InputStreamReader
import java.net.InetAddress
import java.net.ServerSocket
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class YandexMusicDataSourceHttpTest {

    @Test
    fun validateTokenSendsOAuthHeaderAndDoesNotPutTokenInRequestTarget() {
        val token = "test-oauth-token"
        withServer(200, """{"result":{"account":{"login":"listener"}}}""") { server ->
            val state = runBlocking {
                HttpYandexMusicDataSource(baseUrl = server.baseUrl).validateToken(token)
            }

            assertEquals(YandexConnectionState.Ready("listener"), state)
            assertEquals("GET /account/status HTTP/1.1", server.requestLine)
            assertEquals("OAuth $token", server.authorizationHeader)
            assertFalse(server.requestLine.orEmpty().contains(token))
            assertNull(server.serverFailure)
        }
    }

    @Test
    fun revokedTokenRequiresAuthorizationAndIsNotRetried() {
        withServer(401, """{"error":{"message":"unauthorized"}}""") { server ->
            val state = runBlocking {
                HttpYandexMusicDataSource(baseUrl = server.baseUrl).validateToken("revoked-token")
            }
            assertEquals(YandexConnectionState.NeedsAuthorization, state)
        }

        withServer(401, """{"error":{"message":"unauthorized"}}""") { server ->
            val error = fetchFailure(server)
            assertEquals(401, error.httpStatus)
            assertFalse(YandexSyncRetryPolicy.shouldRetry(error, 0))
        }
    }

    @Test
    fun rateLimitAndServerFailuresRemainRetryableWithinAttemptBudget() {
        for (status in listOf(429, 500, 503, 599)) {
            withServer(status, """{"error":{"message":"temporary"}}""") { server ->
                val error = fetchFailure(server)
                assertEquals(status, error.httpStatus)
                assertTrue("HTTP $status should retry", YandexSyncRetryPolicy.shouldRetry(error, 0))
                assertTrue("HTTP $status should retry before the budget is exhausted", YandexSyncRetryPolicy.shouldRetry(error, 4))
                assertFalse("HTTP $status must stop at the retry limit", YandexSyncRetryPolicy.shouldRetry(error, YandexSyncRetryPolicy.MAX_RETRY_COUNT))
            }
        }
    }

    @Test
    fun forbiddenAndMissingEndpointResponsesAreNotRetried() {
        for (status in listOf(403, 404)) {
            withServer(status, """{"error":{"message":"client error"}}""") { server ->
                val error = fetchFailure(server)
                assertEquals(status, error.httpStatus)
                assertFalse("HTTP $status must not retry", YandexSyncRetryPolicy.shouldRetry(error, 0))
            }
        }
    }

    @Test
    fun successfulHistoryRequestUsesConfiguredEndpointAndKeepsCompletenessUnknown() {
        val token = "history-token"
        withServer(200, """{"result":{"historyTabs":[]}}""") { server ->
            val page = runBlocking {
                HttpYandexMusicDataSource(token, server.baseUrl).fetchHistory()
            }

            assertTrue(page.tracks.isEmpty())
            assertNull(page.hasMore)
            assertTrue(page.sourceDescription.contains("полнота истории не подтверждена"))
            assertEquals("GET /music-history?fullModelsCount=200 HTTP/1.1", server.requestLine)
            assertEquals("OAuth $token", server.authorizationHeader)
            assertFalse(server.requestLine.orEmpty().contains(token))
            assertNull(server.serverFailure)
        }
    }

    private fun fetchFailure(server: StubHttpServer): YandexApiException {
        val failure = runCatching {
            runBlocking {
                HttpYandexMusicDataSource("test-token", server.baseUrl).fetchHistory()
            }
        }.exceptionOrNull()
        return failure as? YandexApiException
            ?: throw AssertionError("Expected YandexApiException, received $failure", failure)
    }

    private fun withServer(status: Int, body: String, block: (StubHttpServer) -> Unit) {
        val server = StubHttpServer(status, body)
        try {
            block(server)
        } finally {
            server.close()
        }
    }

    private class StubHttpServer(
        private val status: Int,
        private val responseBody: String
    ) : Closeable {
        private val socket = ServerSocket(0, 1, InetAddress.getByName("127.0.0.1"))

        @Volatile
        var requestLine: String? = null
            private set

        @Volatile
        var authorizationHeader: String? = null
            private set

        @Volatile
        var serverFailure: Throwable? = null
            private set

        val baseUrl: String = "http://127.0.0.1:${socket.localPort}"

        private val thread = Thread(::serve, "yandex-http-test-server").apply {
            isDaemon = true
            start()
        }

        private fun serve() {
            try {
                socket.accept().use { connection ->
                    connection.soTimeout = 5_000
                    val reader = BufferedReader(
                        InputStreamReader(connection.getInputStream(), Charsets.UTF_8)
                    )
                    requestLine = reader.readLine()
                    while (true) {
                        val header = reader.readLine() ?: break
                        if (header.isEmpty()) break
                        if (header.startsWith("Authorization:", ignoreCase = true)) {
                            authorizationHeader = header.substringAfter(':').trim()
                        }
                    }

                    val payload = responseBody.toByteArray(Charsets.UTF_8)
                    val reason = when (status) {
                        200 -> "OK"
                        401 -> "Unauthorized"
                        403 -> "Forbidden"
                        404 -> "Not Found"
                        429 -> "Too Many Requests"
                        in 500..599 -> "Server Error"
                        else -> "Error"
                    }
                    val headers = "HTTP/1.1 $status $reason\r\n" +
                        "Content-Type: application/json; charset=utf-8\r\n" +
                        "Content-Length: ${payload.size}\r\n" +
                        "Connection: close\r\n\r\n"
                    connection.getOutputStream().apply {
                        write(headers.toByteArray(Charsets.UTF_8))
                        write(payload)
                        flush()
                    }
                }
            } catch (error: Throwable) {
                if (!socket.isClosed) serverFailure = error
            }
        }

        override fun close() {
            socket.close()
            thread.join(1_000)
        }
    }
}
