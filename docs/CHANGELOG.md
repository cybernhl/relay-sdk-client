# relay-sdk-client CHANGELOG

## v0.1.0-poc（2026-12-24）

- 2026-12-24：連結 PRODUCTION-PLAN 主副本（relay-market-api docs/PRODUCTION-PLAN.md），不複製內容

- 2026-12-24：SPEC §19 HiveMQ 真 broker 實測同步：MqttConn LWT、announce 切換 rekey、舊 epoch/無證書拒絕（core 實測 15/15）

- 2026-12-24：README History 章節 + docs/CHANGELOG.md；修正狀態敘述與文件索引
- 2026-12-24：SPEC §19：server 群列表、單一 active、主掛點切換次順位 rekey、epoch fencing（`db7ae9d`）
- 2026-12-24：補齊 .gitignore、LICENSE 佔位、SECURITY.md、CI workflow、版本 badge（`3ef6d9b`）
- 2026-12-24：PoC 拆分進 repo：client 執行端（allowlist、dry-run println）+ RelayClientSdk facade + mock_api，核心 vendored（`5dd9273`）
- 2026-12-24：初始骨架：README + docs/integration.md（`093ca5a`）

> 本 repo 全程 private；授權方式待定（見 LICENSE 佔位）。
