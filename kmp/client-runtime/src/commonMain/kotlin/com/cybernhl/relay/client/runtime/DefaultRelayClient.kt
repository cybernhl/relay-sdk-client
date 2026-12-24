package com.cybernhl.relay.client.runtime

import com.cybernhl.relay.client.api.MatchOutcome
import com.cybernhl.relay.client.api.RelayClient
import com.cybernhl.relay.client.api.RelayClientConfig
import com.cybernhl.relay.client.api.RelayRequest
import com.cybernhl.relay.client.api.RelayResponse
import com.cybernhl.relay.client.runtime.executor.AllowlistGate
import com.cybernhl.relay.client.runtime.executor.ClientKvHttpExecutor
import com.cybernhl.relay.envelope.KvPayload
import com.cybernhl.relay.session.SessionState
import com.cybernhl.relay.session.SessionStateMachine
import com.cybernhl.relay.session.TxnDedupe
import com.cybernhl.relay.transport.RelayException

/**
 * Runtime wiring only: session state + txn dedupe + allowlist gate +
 * automatic KV execution. Two-stage processing channel wiring lands
 * with gateway integration; a txn executes at most once (redelivery
 * never re-calls the target).
 */
class DefaultRelayClient(
    private val config: RelayClientConfig,
    private val executor: ClientKvHttpExecutor =
        ClientKvHttpExecutor.create(config.targetHostAllowlist),
) : RelayClient {
    private val machine = SessionStateMachine()
    private val dedupe = TxnDedupe()
    private var outcome: MatchOutcome? = null

    override suspend fun start() {
        machine.transition(SessionState.MATCHING)
        // TODO: bootstrap signaling + handshake via core transport/crypto.
    }

    override suspend fun awaitSessionReady(): Boolean = machine.isActive
    override fun matchOutcome(): MatchOutcome? = outcome

    override suspend fun relayRequest(request: RelayRequest): RelayResponse {
        if (!machine.isActive) throw RelayException.SessionExpired()
        AllowlistGate(config.targetHostAllowlist).checkOrigin(AllowlistGate.originOf(request.url))
        // TODO: prepare-request -> executeProcessed -> process-response.
        throw RelayException.TransportUnavailable("channel wiring pending")
    }

    /**
     * SDK-internal automatic step between prepare-request and
     * process-response: rebuild the processed KV request, post it to
     * the target from this device's network via Ktor, and KV-encode
     * the raw response for the server. Claimed once per txn.
     */
    internal suspend fun executeProcessed(
        txnId: String,
        requestUrl: String,
        prepared: KvPayload,
    ): KvPayload {
        if (!dedupe.claim(txnId)) throw RelayException.PeerRejected("duplicate txn")
        return executor.execute(AllowlistGate.originOf(requestUrl), prepared)
    }

    override suspend fun stop() {
        if (machine.state != SessionState.CLOSED && machine.state != SessionState.FAILED) {
            machine.transition(SessionState.CLOSED)
        }
    }
}
