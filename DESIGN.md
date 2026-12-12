# DESIGN.md

本文件說明 **PreorderMeals** 的核心設計決策、狀態機規則、併發控管與規格未明處的假設。

## 1. 交付與執行環境假設

- **持久化資料庫**：正式／容器啟動採用 PostgreSQL（`docker-compose.yml`），測試環境沿用記憶體資料庫以利快速執行單元與整合測試。
- **管理員權限**：`/admin/**` 透過 `X-Admin-Token` 驗證，預設為 `admin-secret`，可由環境變數 `APP_ADMIN_TOKEN`（對應 `app.admin-token`）覆寫。

## 2. 訂單狀態流轉與逾時判定

- **狀態集合**：`pending_payment`、`paid`、`cancelled`、`completed`、`expired`。
- **合法轉移假設**：
  - `pending_payment` -> `paid`（付款）、`cancelled`（取消）、`expired`（逾時）
  - `paid` -> `completed`（完成取餐）或依業務規則取消
  - `cancelled`、`completed`、`expired` 為終態，不再重複流轉或重複回補庫存／限購額度。
- **逾時與回補**：逾時訂單由排程／服務統一收斂處理，將狀態改為 `expired` 並同步回補商品庫存與扣回客戶已購額度，避免重複回補導致數據膨脹。

## 3. 併發、庫存與累計限購

- **悲觀鎖**：下單、扣庫存與檢查／更新客戶累計限購（`CustomerProductQuota`）放在同一交易內，使用悲觀寫鎖（`PESSIMISTIC_WRITE`）避免超賣與超買。
- **累計限購範圍**：以「同一位顧客（`customerId`）＋同一商品（`productId`）」累計已佔用數量，而非單筆訂單上限。

## 4. 冪等鍵（`Idempotency-Key`）假設

- **綁定維度**：冪等鍵與顧客身分綁定，避免不同顧客之間互相干擾或誤取他人訂單。
- **併發衝突處理**：當相同 `(customerId, Idempotency-Key)` 併發寫入撞上唯一約束時，應接住例外並查詢回傳既有訂單，而非直接暴露 `500` 錯誤。