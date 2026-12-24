# Spring Boot 整合（relay-sdk-client）

JVM 專用 starter 模組 `kmp/spring-boot-starter`，Spring Boot 3.4 / Java 17 / Kotlin 2.0。
公開介面只有 `RelayClient` bean 與 `relay.client.*` 設定，不露傳輸細節。
盲寫先行，未本機跑 gradle，由 CI／整合者環境驗證；starter 依賴 KMP runtime 的
JVM variant，需 core sibling composite build 或已發布 core artifacts 才會被 include。

## 加入依賴

```kotlin
dependencies {
    implementation("com.cybernhl.relay:spring-boot-starter:0.2.0-SNAPSHOT")
    // WebFlux 或 servlet 擇一
    implementation("org.springframework.boot:spring-boot-starter-webflux")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-reactor")
}
```

## application.yml

```yaml
relay:
  client:
    enabled: true
    app-key: ${RELAY_APP_KEY}        # 環境變數注入，勿 commit 真 key
    service-id: demo-service
    target-host-allowlist: [example.com]  # SSRF 防跳板，只准列出 host
    max-payload-bytes: 262144
    auto-start: true                  # context ready 後自動 start session
```

Starter 自動註冊 `RelayClient` bean 與 lifecycle（SmartLifecycle：
啟動時 `start()`、關閉時 `stop()`）。自己定義 `RelayClient` bean 可覆寫；
`relay.client.enabled=false` 完全停用。

## WebFlux 範例（suspend controller）

```kotlin
@RestController
class RelayController(private val client: RelayClient) {
    @PostMapping("/relay/request")
    suspend fun request(@RequestBody body: DemoRequest): DemoResponse {
        val response = client.relayRequest(
            RelayRequest(body.method, body.url, body.headers, body.body))
        return DemoResponse(response.status, response.headers, response.body)
    }
}
```

完整可跑範例：`kmp/sample-spring-boot`（含 `/relay/status`、`/relay/request`）。

## Servlet 範例（spring-boot-starter-web）

Servlet handler 是阻塞式，用 `runBlocking` 橋接 suspend facade，
或回傳 `DeferredResult` 在 coroutine scope 內完成：

```kotlin
@RestController
class RelayController(private val client: RelayClient) {
    @PostMapping("/relay/request")
    fun request(@RequestBody body: DemoRequest): DemoResponse = runBlocking {
        val response = client.relayRequest(
            RelayRequest(body.method, body.url, body.headers, body.body))
        DemoResponse(response.status, response.headers, response.body)
    }
}
```

高併發 servlet 場景建議改 WebFlux，避免阻塞 servlet thread 等媒合 session。

## 測試

`spring-boot-starter/src/test` 有 ApplicationContextRunner 測試：
properties 正確時註冊 bean、`enabled=false` 時不註冊。
