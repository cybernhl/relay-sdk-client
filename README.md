# relay-sdk-client

[![CI](https://github.com/cybernhl/relay-sdk-client/actions/workflows/ci.yml/badge.svg)](https://github.com/cybernhl/relay-sdk-client/actions/workflows/ci.yml)

Version: `v0.1.0-poc`（PoC 階段，介面可能變更）

Client SDK — execution-side integration: send requests through a matched session and receive processed responses.

Client SDK：執行端整合，經媒合 session 送出請求、接收加工後回應

## 職責

執行端 SDK：整合者送出請求、接收加工後回應；媒合、交握與 session 由 SDK 內部接管，公開介面只露 request/session。

## 結構（對照 core / shared / app 分層）

本 repo 是 **shared 層（執行端 SDK）**：整合者只送請求、收加工後回應；core 模組 vendored 自 relay-sdk-core（見 VENDORED.md）。

```
relay-sdk-client/
├── relay_sdk_client/
│   ├── sdk.py            公開 facade（request/session）
│   ├── client.py         執行端：allowlist、dry-run println
│   ├── mock_api.py       測試用 mock 目標 API
│   └── common/peer/init_brokers/server_group/…   vendored 共用模組
├── kmp/
│   ├── client-api/       公開介面（RelayClient/Config/Messages）
│   ├── client-runtime/   執行期：自動執行、allowlist、HTTP executor
│   ├── spring-boot-starter/  Spring Boot autoconfigure + properties
│   └── sample/、sample-spring-boot/   範例 app
├── docs/                 整合、KMP、Spring Boot 文件
└── tests/                Python smoke test
```

| 模組 | 職責 |
|---|---|
| `sdk.py` / `kmp/client-api` | 整合者唯一入口：送請求、收回應、session 狀態 |
| `client.py` / `client-runtime` | 加工後請求的實際執行（allowlist、dry-run） |
| vendored 共用模組 | 媒合/加密/session/§19 群組切換，來源見 VENDORED.md |
| `kmp/spring-boot-starter` | Spring Boot 整合（bean 偵測、lifecycle） |
| `kmp/sample*` | 最小範例與 Spring Boot demo app |

## 快速開始

```bash
pip install -r requirements.txt
python3 tests/test_smoke.py
RELAY_DRY_RUN=1 python3 tests/test_smoke.py   # dry-run println 模式
# 整合方式見 docs/integration.md；KMP/Spring Boot 見 docs/kmp.md、docs/spring-boot.md
# KMP 建置走 GitHub Actions（不本機跑 Gradle）
```

## 與其他 repo 的關係

| Repo | 職責 |
|---|---|
| relay-market-web | 商城前端 |
| relay-market-api | 商城後端 |
| relay-init-gateway | 信令閘道 |
| relay-sdk-core | SDK 共用核心（私有） |
| relay-sdk-server | 加工端 SDK |
| relay-sdk-client | 執行端 SDK |
| relay-demo-server-app | 加工端示意 app |
| relay-demo-client-app | 執行端示意 app（含 Android demo） |

## 狀態

PoC 已拆分進本 repo（`v0.1.0-poc`），機制經本地 PoC 與 smoke test 驗證；尚未發布正式版，介面可能變更。

## 文件索引

- [docs/README.md](docs/README.md)：文件總索引
- [docs/integration.md](docs/integration.md)：整合規劃
- [docs/kmp.md](docs/kmp.md)：KMP SDK 骨架（Phase 4）
- [docs/spring-boot.md](docs/spring-boot.md)：Spring Boot starter 整合
- [VENDORED.md](VENDORED.md)：vendored 模組來源
- [docs/CHANGELOG.md](docs/CHANGELOG.md)：變更歷史

## PoC 程式碼

`relay_sdk_client/`：client（執行端，allowlist、dry-run println `RELAY_DRY_RUN=1`）+ sdk facade + mock_api（測試用）。核心模組 vendored，見 [VENDORED.md](VENDORED.md)。測試：`python3 tests/test_smoke.py`。

## Server 群組與容錯（SPEC §19）

Client 持有 server 群列表（優先序、商城簽章證書、endpoint/topic；無證書/偽造/過期 server 拒絕），同時只連一台 active server；主 server 掛點以 presence/LWT 標記 + 低頻心跳連續失敗閾值偵測，經商城 epoch/lease fencing 宣告自動切換次順位並 rekey（新 ephemeral session key，舊 key 銷毀），未完成 txn 標記失敗不重打，狀態（seq/配額/KV）由 wrapped 上下文延續。實作見 `relay_sdk_client/server_group.py`（vendored 自 relay-sdk-core）；KV/JSON canonical 編碼、body base64，MD5 不用於傳輸。

> PoC 轉正式規劃：[PRODUCTION-PLAN（relay-market-api 主副本）](https://github.com/cybernhl/relay-market-api/blob/main/docs/PRODUCTION-PLAN.md)，本 repo 不複製內容。

> Git 規則：動手前先 fetch / pull --rebase 同步、不開分支、不 force push，見 [docs/git-workflow.md](docs/git-workflow.md)。

> 授權：`LICENSE` 目前為 proprietary 佔位（All rights reserved），正式授權方式待 owner 決定；public 前須先定版，勿逕行套用開源授權。

## History / 變更歷史

| 日期 | 版本 | 變更 |
|---|---|---|
| 2026-12-29 | v0.1.0-poc | public 前整理：README 補結構圖/模組職責表/快速開始/文件索引、LICENSE 佔位提醒；secret 與 transport 洩漏掃描（見 docs/CHANGELOG） |
| 2026-12-24 | v0.1.0-poc | 初始骨架：README + docs/integration.md（`093ca5a`） |
| 2026-12-24 | v0.1.0-poc | PoC 拆分進 repo：client 執行端（allowlist、dry-run println）+ RelayClientSdk facade + mock_api，核心 vendored（`5dd9273`） |
| 2026-12-24 | v0.1.0-poc | 補齊 .gitignore、LICENSE 佔位、SECURITY.md、CI workflow、版本 badge（`3ef6d9b`） |
| 2026-12-24 | v0.1.0-poc | SPEC §19：server 群列表、單一 active、主掛點切換次順位 rekey、epoch fencing（`db7ae9d`） |
| 2026-12-24 | v0.1.0-poc | README History 章節 + docs/CHANGELOG.md；修正狀態敘述與文件索引 |
| 2026-12-24 | v0.1.0-poc | SPEC §19 HiveMQ 真 broker 實測同步：MqttConn LWT、announce 切換 rekey、舊 epoch/無證書拒絕（core 實測 15/15） |
| 2026-12-24 | v0.1.0-poc | README/docs 連結 PRODUCTION-PLAN 主副本（relay-market-api） |

| 2026-12-24 | v0.2.0-SNAPSHOT | KMP 骨架（Phase 4）：`kmp/` 模組化單一職責、JVM/Android/iOS targets、CI 三 job；未本機編譯，CI 驗證 |

| 2026-12-24 | v0.1.0-poc | Git 工作規則：fetch/pull 先行、不開分支（docs/git-workflow.md） |

| 2026-12-24 | v0.2.0-SNAPSHOT | KMP 修正：android {} 改 extensions.configure<LibraryExtension>；CI 補 spring-starter job（sibling core composite build，需 RELAY_CORE_REPO_TOKEN secret，無 secret 警告跳過）；不本機跑 gradle，CI 驗證 |

| 2026-12-24 | v0.2.0-SNAPSHOT | Ktor 跨平台自動執行：processed KV 重組 post target、response KV 化（盲寫，CI 驗證） |

完整紀錄見 [docs/CHANGELOG.md](docs/CHANGELOG.md)。

## KMP SDK（Phase 4）

`kmp/`：Kotlin Multiplatform + Ktor，client-api/client-runtime/sample 三模組。詳見 [docs/kmp.md](docs/kmp.md)。未本機編譯，CI 驗證。
- 2026-12-24 KMP CI blind fix: Android target gated by RELAY_ANDROID=1 (runner ANDROID_HOME no longer hijacks JVM/iOS jobs), Android/iOS jobs continue-on-error with SDK34 install, iOS job compiles Kotlin/Native instead of missing XCFramework task.
| 2026-12-24 | v0.2.0-SNAPSHOT | Spring Boot starter：`kmp/spring-boot-starter` autoconfigure + `relay.client.*` properties + RelayClient bean/lifecycle，WebFlux/servlet 範例與 sample-spring-boot demo app（盲寫，CI 驗證） |
