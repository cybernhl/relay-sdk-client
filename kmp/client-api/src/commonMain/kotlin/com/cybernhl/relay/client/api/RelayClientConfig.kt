package com.cybernhl.relay.client.api

/**
 * Integrator configuration only. Target allowlist defends against the
 * client being abused as a jump host (SSRF): only listed hosts execute.
 */
data class RelayClientConfig(
    val appKey: String,
    val serviceId: String,
    val targetHostAllowlist: Set<String>,
    val maxPayloadBytes: Int = 256 * 1024,
)
