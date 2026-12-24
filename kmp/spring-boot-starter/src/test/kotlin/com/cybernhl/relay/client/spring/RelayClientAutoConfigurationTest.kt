package com.cybernhl.relay.client.spring

import com.cybernhl.relay.client.api.RelayClient
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test
import org.springframework.boot.autoconfigure.AutoConfigurations
import org.springframework.boot.test.context.runner.ApplicationContextRunner

class RelayClientAutoConfigurationTest {
    private val runner = ApplicationContextRunner()
        .withConfiguration(AutoConfigurations.of(RelayClientAutoConfiguration::class.java))

    @Test
    fun `registers RelayClient bean from properties`() {
        runner.withPropertyValues(
            "relay.client.app-key=demo",
            "relay.client.service-id=demo-service",
            "relay.client.target-host-allowlist=example.com",
            "relay.client.auto-start=false",
        ).run { context ->
            assertThat(context).hasSingleBean(RelayClient::class.java)
            assertThat(context).hasSingleBean(RelayClientLifecycle::class.java)
        }
    }

    @Test
    fun `disabled property registers nothing`() {
        runner.withPropertyValues("relay.client.enabled=false").run { context ->
            assertThat(context).doesNotHaveBean(RelayClient::class.java)
        }
    }
}
