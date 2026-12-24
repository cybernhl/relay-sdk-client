import com.cybernhl.relay.client.api.RelayClientConfig
import com.cybernhl.relay.client.runtime.DefaultRelayClient
import kotlinx.coroutines.runBlocking

/** Demo app import example: only the public client SDK surface is used. */
fun main() = runBlocking {
    val client = DefaultRelayClient(
        RelayClientConfig(appKey = "demo", serviceId = "demo-service",
            targetHostAllowlist = setOf("example.com")))
    println("demo client constructed; sessionReady=" + client.awaitSessionReady())
}
