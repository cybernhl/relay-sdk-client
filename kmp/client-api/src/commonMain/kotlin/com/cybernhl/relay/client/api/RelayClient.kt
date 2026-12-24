package com.cybernhl.relay.client.api

/**
 * Public client facade only. The client executes the processed request
 * from its own network and returns the processed response.
 * Mirrors Python PoC RelayClientSdk (start/session_ready/match_outcome/relay_request).
 */
interface RelayClient {
    suspend fun start()
    suspend fun awaitSessionReady(): Boolean
    fun matchOutcome(): MatchOutcome?
    suspend fun relayRequest(request: RelayRequest): RelayResponse
    suspend fun stop()
}

sealed interface MatchOutcome {
    data class Matched(val matchId: String) : MatchOutcome
    data class Voided(val reason: String) : MatchOutcome
}
