# 整合規劃

- RelayClient request/session API
- 執行端 allowlist 與本機入口認證
- dry-run/println 展示模式
- 錯誤映射為中性錯誤碼

狀態：PoC 已實作對應機制並拆分進 repo（v0.1.0-poc）；正式版依驗證結果逐步落實。

## Server 群組與容錯（SPEC §19）

- 持有群列表（優先序+證書+endpoint/topic），同時只連一台 active server；無有效商城證書的 server 不加入列表。
- 主掛點：presence/LWT 標記 + 低頻心跳連續失敗達閾值 → 商城 epoch 宣告 → 切次順位、rekey、未完成 txn 失敗不重打。
- 舊 epoch 宣告/訊息拒絕；同 epoch 衝突拒絕（防腦裂）。
