package com.cybernhl.relay.client.runtime.executor

import io.ktor.client.HttpClient
import io.ktor.client.engine.darwin.Darwin

actual fun createExecutorHttpClient(): HttpClient =
    HttpClient(Darwin) { expectSuccess = false; followRedirects = false }
