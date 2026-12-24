package com.cybernhl.relay.client.runtime.executor

import com.cybernhl.relay.transport.RelayException

/**
 * Target allowlist gate only (SSRF / jump-host defense): the client
 * executes a processed request only against an allowlisted origin
 * host, checked again at execution time, not only at request intake.
 */
class AllowlistGate(private val allowlist: Set<String>) {
    fun checkOrigin(origin: String) {
        val host = hostOf(origin)
        if (host.isEmpty() || host !in allowlist) {
            throw RelayException.PeerRejected("target not allowlisted")
        }
    }

    companion object {
        fun hostOf(url: String): String =
            url.substringAfter("://", "").substringBefore("/").substringBefore(":").lowercase()

        fun originOf(url: String): String {
            val scheme = url.substringBefore("://", "")
            val authority = url.substringAfter("://", "").substringBefore("/")
            return if (scheme.isEmpty() || authority.isEmpty()) "" else "$scheme://$authority"
        }
    }
}
