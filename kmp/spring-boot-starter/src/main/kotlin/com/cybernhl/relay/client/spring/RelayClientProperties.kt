package com.cybernhl.relay.client.spring

import com.cybernhl.relay.client.api.RelayClientConfig
import org.springframework.boot.context.properties.ConfigurationProperties

/**
 * Integrator-facing properties only (relay.client.*).
 * Example:
 * relay:
 *   client:
 *     app-key: ${RELAY_APP_KEY}
 *     service-id: demo-service
 *     target-host-allowlist: [example.com]
 */
@ConfigurationProperties(prefix = "relay.client")
class RelayClientProperties {
    var enabled: Boolean = true
    var appKey: String = ""
    var serviceId: String = ""
    var targetHostAllowlist: List<String> = emptyList()
    var maxPayloadBytes: Int = 256 * 1024

    /** Start the session when the application context is ready. */
    var autoStart: Boolean = true

    fun toConfig(): RelayClientConfig {
        require(appKey.isNotBlank()) { "relay.client.app-key must be set" }
        require(serviceId.isNotBlank()) { "relay.client.service-id must be set" }
        require(targetHostAllowlist.isNotEmpty()) {
            "relay.client.target-host-allowlist must list at least one host"
        }
        return RelayClientConfig(
            appKey = appKey,
            serviceId = serviceId,
            targetHostAllowlist = targetHostAllowlist.toSet(),
            maxPayloadBytes = maxPayloadBytes,
        )
    }
}
