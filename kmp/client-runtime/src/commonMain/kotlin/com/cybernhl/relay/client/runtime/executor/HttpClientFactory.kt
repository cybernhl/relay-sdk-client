package com.cybernhl.relay.client.runtime.executor

import io.ktor.client.HttpClient

/**
 * Platform engine selection only: CIO on JVM/Android, Darwin on iOS.
 * Redirects off and error status not thrown, so the raw response is
 * KV-encoded for process-response exactly as received.
 */
expect fun createExecutorHttpClient(): HttpClient
