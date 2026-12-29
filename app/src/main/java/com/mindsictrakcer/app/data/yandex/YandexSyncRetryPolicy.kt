package com.mindsictrakcer.app.data.yandex

import java.io.IOException

/**
 * Bounded retry policy for transient Yandex/network failures.
 *
 * WorkManager applies the configured exponential delay. runAttemptCount is zero for
 * the first execution, so five retries allow at most six total attempts.
 */
internal object YandexSyncRetryPolicy {
    const val MAX_RETRY_COUNT = 5

    fun shouldRetry(error: Throwable, runAttemptCount: Int): Boolean {
        if (runAttemptCount < 0 || runAttemptCount >= MAX_RETRY_COUNT) return false
        return when (error) {
            is YandexApiException ->
                error.httpStatus == 429 || error.httpStatus in 500..599
            is IOException -> true
            else -> false
        }
    }
}
