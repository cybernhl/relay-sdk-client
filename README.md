# relay-sdk-client

[![CI](https://github.com/cybernhl/relay-sdk-client/actions/workflows/ci.yml/badge.svg)](https://github.com/cybernhl/relay-sdk-client/actions/workflows/ci.yml)

Version: `v0.1.0-poc`（PoC 階段，介面可能變更）

Client SDK — execution-side integration: send requests through a matched session and receive processed responses.

Client SDK：執行端整合，經媒合 session 送出請求、接收加工後回應

## 職責

執行端 SDK：整合者送出請求、接收加工後回應；媒合、交握與 session 由 SDK 內部接管，公開介面只露 request/session。

## 與其他 repo 的關係

| Repo | 職責 |
|---|---|
| relay-market-web | 商城前端 |
| relay-market-api | 商城後端 |
| relay-init-gateway | 信令閘道 |
| relay-sdk-core | SDK 共用核心（私有） |
| relay-sdk-server | 加工端 SDK |
| relay-sdk-client | 執行端 SDK |

## 狀態

PoC 規劃中：機制已在本地 PoC 驗證，本 repo 為正式拆分骨架，尚未發布。

## 文件

見 [docs/](docs/README.md)。

## PoC 程式碼

`relay_sdk_client/`：client（執行端，allowlist、dry-run println `RELAY_DRY_RUN=1`）+ sdk facade + mock_api（測試用）。核心模組 vendored，見 [VENDORED.md](VENDORED.md)。測試：`python3 tests/test_smoke.py`。
