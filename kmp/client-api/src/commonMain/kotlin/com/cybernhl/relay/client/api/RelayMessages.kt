package com.cybernhl.relay.client.api

/** Request/response value types only. Headers preserve order and duplicates. */
data class KvEntry(val name: String, val value: String)

data class RelayRequest(
    val method: String,
    val url: String,
    val headers: List<KvEntry> = emptyList(),
    val body: ByteArray = ByteArray(0),
) {
    override fun equals(other: Any?): Boolean =
        other is RelayRequest && method == other.method && url == other.url &&
            headers == other.headers && body.contentEquals(other.body)
    override fun hashCode(): Int =
        31 * (31 * method.hashCode() + url.hashCode()) + body.contentHashCode()
}

data class RelayResponse(
    val status: Int,
    val headers: List<KvEntry> = emptyList(),
    val body: ByteArray = ByteArray(0),
) {
    override fun equals(other: Any?): Boolean =
        other is RelayResponse && status == other.status &&
            headers == other.headers && body.contentEquals(other.body)
    override fun hashCode(): Int = 31 * status + body.contentHashCode()
}
