package com.cybernhl.relay.client.sample

import com.cybernhl.relay.client.api.KvEntry
import com.cybernhl.relay.client.api.RelayClient
import com.cybernhl.relay.client.api.RelayRequest
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RestController

/**
 * WebFlux integration example: suspend controller functions call the
 * injected RelayClient bean directly. For servlet (spring-boot-starter-web)
 * use the same controller with runBlocking { client.relayRequest(...) }
 * or a suspend handler via kotlinx-coroutines-reactor; see docs/spring-boot.md.
 */
@RestController
class DemoRelayController(private val client: RelayClient) {

    @GetMapping("/relay/status")
    suspend fun status(): Map<String, Any?> = mapOf(
        "sessionReady" to client.awaitSessionReady(),
        "matchOutcome" to client.matchOutcome()?.toString(),
    )

    @PostMapping("/relay/request")
    suspend fun request(@RequestBody body: DemoRequest): DemoResponse {
        val response = client.relayRequest(
            RelayRequest(
                method = body.method,
                url = body.url,
                headers = body.headers.map { KvEntry(it.name, it.value) },
                body = body.body.toByteArray(Charsets.UTF_8),
            ),
        )
        return DemoResponse(
            status = response.status,
            headers = response.headers.map { DemoHeader(it.name, it.value) },
            body = response.body.toString(Charsets.UTF_8),
        )
    }
}

data class DemoHeader(val name: String, val value: String)
data class DemoRequest(
    val method: String,
    val url: String,
    val headers: List<DemoHeader> = emptyList(),
    val body: String = "",
)
data class DemoResponse(val status: Int, val headers: List<DemoHeader>, val body: String)
