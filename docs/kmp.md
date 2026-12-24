# KMP SDK 骨架（Phase 4）

`kmp/` 為 Kotlin Multiplatform + Ktor 專案，模組化單一職責：client-api/client-runtime/sample 三模組。

- Targets：JVM（jar）、Android（AAR，`ANDROID_HOME` 設定時啟用）、iOS x64/arm64/simulator（XCFramework 由 CI macOS 建）
- 版本：Kotlin 2.0.21、Ktor 3.0.3、AGP 8.7.3、Gradle 8.11.1、JDK 17
- 加密：Ed25519/X25519/HKDF-SHA256/ChaCha20-Poly1305，不用 RSA；解密失敗零容忍
- expect/actual 平台層：platform（名稱/時鐘/CSPRNG）、crypto（JVM 用 JDK 內建實作；Android/iOS 待 Keystore/Secure Enclave 或 Rust core 經 UniFFI）
- Python PoC 為行為對照，PoC tests 為遷移向量

## 驗證狀態

**未本機編譯**：開發機 Gradle daemon 連 127.0.0.1 被擋，依 Sit 指示盲寫先行、不觸發 Gradle 網路請求。
由 GitHub Actions `kmp-ci.yml` 驗證：JVM test+jar、Android AAR、iOS XCFramework 三 job。
gradle-wrapper.jar 待 CI 或可正常跑 Gradle 的機器產生（`gradle wrapper`），CI 以 setup-gradle 提供 Gradle。

## 自動執行（SDK 內部，Ktor 跨平台）

client 拆解 processed KV、重組並 post 到 target 是 SDK 內自動處理，整合者不碰：

1. `prepare-request` 收到 processed KV（method/path/query pair-array/headers pair-array/body_b64）
2. `AllowlistGate` 執行前再驗 origin host（SSRF 防跳板）
3. `ClientKvHttpExecutor`（client-runtime `executor/`，單一職責分檔）經 core `KtorHttpExecutor`
   重組：path 已 percent-encoded、query 編碼保序保重複、headers pair-array 保序保重複、
   engine-owned/framing header 剝除、body base64 解碼；framing 檢查拒絕 CL/TE 來自 KV
4. Ktor post 到 target（engine：JVM/Android CIO、iOS Darwin；不跟 redirect、錯誤 status 不 throw）
5. 原始 response KV 化回 server 做 `process-response`：status、headers pair-array
   （Set-Cookie 不逗號合併）、body 原 bytes base64——body 可能是加工層密文，client 不解、無 key
6. 同一 txn 只執行一次（dedupe claim），重送不重打 target

公開介面（client-api）不露傳輸字眼；executor 為 runtime 內部模組。
