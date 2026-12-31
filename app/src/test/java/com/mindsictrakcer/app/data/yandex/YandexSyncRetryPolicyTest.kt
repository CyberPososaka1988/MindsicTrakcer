package com.mindsictrakcer.app.data.yandex

import java.io.IOException
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class YandexSyncRetryPolicyTest {
    @Test
    fun retriesNetworkFailuresOnlyWithinConfiguredAttemptBudget() {
        val networkError = IOException("connection reset")

        assertTrue(YandexSyncRetryPolicy.shouldRetry(networkError, 0))
        assertTrue(YandexSyncRetryPolicy.shouldRetry(networkError, 4))
        assertFalse(YandexSyncRetryPolicy.shouldRetry(networkError, 5))
        assertFalse(YandexSyncRetryPolicy.shouldRetry(networkError, -1))
    }

    @Test
    fun retriesRateLimitAndServerErrorsButNotAuthorizationOrOtherClientErrors() {
        assertTrue(YandexSyncRetryPolicy.shouldRetry(YandexApiException(429, "rate limited"), 0))
        assertTrue(YandexSyncRetryPolicy.shouldRetry(YandexApiException(500, "server error"), 0))
        assertTrue(YandexSyncRetryPolicy.shouldRetry(YandexApiException(599, "server error"), 0))

        assertFalse(YandexSyncRetryPolicy.shouldRetry(YandexApiException(401, "unauthorized"), 0))
        assertFalse(YandexSyncRetryPolicy.shouldRetry(YandexApiException(403, "forbidden"), 0))
        assertFalse(YandexSyncRetryPolicy.shouldRetry(YandexApiException(404, "not found"), 0))
        assertFalse(YandexSyncRetryPolicy.shouldRetry(YandexApiException(429, "rate limited"), 5))
    }

    @Test
    fun doesNotRetryProgrammingOrUnexpectedFailures() {
        assertFalse(YandexSyncRetryPolicy.shouldRetry(IllegalStateException("invalid state"), 0))
    }
}
