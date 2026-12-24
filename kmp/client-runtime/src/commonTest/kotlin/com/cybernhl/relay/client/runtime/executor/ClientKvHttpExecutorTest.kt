package com.cybernhl.relay.client.runtime.executor

import com.cybernhl.relay.envelope.BodyBase64
import com.cybernhl.relay.envelope.KvEntry
import com.cybernhl.relay.envelope.KvPayload
import com.cybernhl.relay.transport.RelayException
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.client.request.headers
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

class ClientKvHttpExecutorTest {
    @Test
    fun rebuildsPostAndKvEncodesWeirdResponse() = runTest {
        var seenUrl = ""
        var seenDup: List<String>? = null
        val engine = MockEngine { request ->
            seenUrl = request.url.toString()
            seenDup = request.headers.getAll("X-Dup")
            respond(
                content = byteArrayOf(0, -1, 42),
                status = HttpStatusCode.MultiStatus,
                headers = headersOf(
                    HttpHeaders.SetCookie to listOf("a=1; Expires=Wed, 21 Oct 2015 07:28:00 GMT", "b=2"),
                    "X-Weird" to listOf(""),
                ),
            )
        }
        val executor = ClientKvHttpExecutor.withClient(
            setOf("api.example.com"),
            HttpClient(engine) { expectSuccess = false; followRedirects = false },
        )
        val prepared = KvPayload(
            method = "POST",
            path = "/submit",
            headers = listOf(KvEntry("X-Dup", "1"), KvEntry("X-Dup", "2")),
            query = listOf(KvEntry("q", "a b"), KvEntry("q", "2")),
            bodyB64 = BodyBase64.encode("hello".encodeToByteArray()),
        )
        val kv = executor.execute("https://api.example.com", prepared)
        assertEquals("https://api.example.com/submit?q=a%20b&q=2", seenUrl)
        assertEquals(listOf("1", "2"), seenDup)
        assertEquals(207, kv.status)
        assertEquals(2, kv.headers.count { it.name.equals("Set-Cookie", true) })
        assertTrue(BodyBase64.decode(kv.bodyB64).contentEquals(byteArrayOf(0, -1, 42)))
    }

    @Test
    fun nonAllowlistedOriginRejectedBeforeNetwork() = runTest {
        val executor = ClientKvHttpExecutor.withClient(
            setOf("api.example.com"),
            HttpClient(MockEngine { error("must not be called") }),
        )
        assertFailsWith<RelayException.PeerRejected> {
            executor.execute("https://169.254.169.254", KvPayload(method = "GET", path = "/"))
        }
    }
}
