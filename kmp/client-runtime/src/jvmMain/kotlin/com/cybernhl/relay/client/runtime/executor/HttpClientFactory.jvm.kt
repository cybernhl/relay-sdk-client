package com.cybernhl.relay.client.runtime.executor

import io.ktor.client.HttpClient
import io.ktor.client.engine.cio.CIO

actual fun createExecutorHttpClient(): HttpClient =
    HttpClient(CIO) { expectSuccess = false; followRedirects = false }
