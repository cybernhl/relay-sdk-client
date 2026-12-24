package com.cybernhl.relay.client.runtime.executor

import com.cybernhl.relay.envelope.KvPayload
import com.cybernhl.relay.transport.KtorHttpExecutor
import com.cybernhl.relay.transport.KvHttpExecutor as CoreKvHttpExecutor
import io.ktor.client.HttpClient

/**
 * Client-side automatic execution only: allowlist gate, then the
 * shared Ktor executor rebuilds the processed KV request
 * (method/path/query pair-array/headers pair-array/body bytes),
 * posts it from this device's own network, and KV-encodes the raw
 * response (pair-array headers, body untouched — it may be
 * processing-layer ciphertext this client cannot decrypt).
 * Integrators never call this directly; DefaultRelayClient wires it
 * between prepare-request and process-response.
 */
class ClientKvHttpExecutor(
    private val gate: AllowlistGate,
    private val delegate: CoreKvHttpExecutor,
) : CoreKvHttpExecutor {
    override suspend fun execute(origin: String, prepared: KvPayload): KvPayload {
        gate.checkOrigin(origin)
        return delegate.execute(origin, prepared)
    }

    companion object {
        fun create(allowlist: Set<String>): ClientKvHttpExecutor =
            ClientKvHttpExecutor(AllowlistGate(allowlist), KtorHttpExecutor(createExecutorHttpClient()))

        /** Test seam: inject a MockEngine-backed client. */
        fun withClient(allowlist: Set<String>, client: HttpClient): ClientKvHttpExecutor =
            ClientKvHttpExecutor(AllowlistGate(allowlist), KtorHttpExecutor(client))
    }
}
