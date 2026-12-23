package com.nuvio.app.core.concurrent

import kotlinx.coroutines.CancellationException

/**
 * Executes [block] inside [runCatching] while preserving structured concurrency by
 * rethrowing [CancellationException] instead of wrapping it as a failure [Result].
 */
internal inline fun <R> suspendRunCatching(block: () -> R): Result<R> =
    try {
        Result.success(block())
    } catch (cancelled: CancellationException) {
        throw cancelled
    } catch (error: Throwable) {
        Result.failure(error)
    }
