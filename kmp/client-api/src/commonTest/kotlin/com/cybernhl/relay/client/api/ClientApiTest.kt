package com.cybernhl.relay.client.api

import kotlin.test.Test
import kotlin.test.assertEquals

class ClientApiTest {
    @Test fun requestValueType() {
        val r = RelayRequest("GET", "https://example.com/a")
        assertEquals("GET", r.method)
    }
}
