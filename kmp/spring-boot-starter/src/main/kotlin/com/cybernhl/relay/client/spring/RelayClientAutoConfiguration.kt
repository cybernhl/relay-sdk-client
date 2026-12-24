package com.cybernhl.relay.client.spring

import com.cybernhl.relay.client.api.RelayClient
import com.cybernhl.relay.client.runtime.DefaultRelayClient
import org.springframework.boot.autoconfigure.AutoConfiguration
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty
import org.springframework.boot.context.properties.EnableConfigurationProperties
import org.springframework.context.annotation.Bean

/**
 * Registers a RelayClient bean from relay.client.* properties.
 * Define your own RelayClient bean to override; set
 * relay.client.enabled=false to disable entirely.
 */
@AutoConfiguration
@EnableConfigurationProperties(RelayClientProperties::class)
@ConditionalOnProperty(prefix = "relay.client", name = ["enabled"], matchIfMissing = true)
class RelayClientAutoConfiguration {

    @Bean
    @ConditionalOnMissingBean(RelayClient::class)
    fun relayClient(properties: RelayClientProperties): RelayClient =
        DefaultRelayClient(properties.toConfig())

    @Bean
    @ConditionalOnMissingBean(RelayClientLifecycle::class)
    fun relayClientLifecycle(
        client: RelayClient,
        properties: RelayClientProperties,
    ): RelayClientLifecycle = RelayClientLifecycle(client, properties.autoStart)
}
