# PreorderMeals

預購餐點後端服務，提供商品查詢與建立、會員下單與訂單操作、管理員訂單處理，以及庫存鎖定、每人累計限購與逾期自動過期回補機制。

## 技術堆疊

- Java 17 / Spring Boot
- Spring Web / Spring Data JPA / Bean Validation
- H2 / 關聯式資料庫（支援悲觀鎖與唯一約束）
- JUnit 5 / Mockito

## 權限與身分驗證（`AuthInterceptor`）

`WebConfig` 將 `/admin/**` 與 `/orders/**` 納入 `AuthInterceptor` 攔截：

- **管理員路徑（`/admin/**`）**：需帶 `X-Admin-Token` 標頭（預設值為 `admin-secret`，可透過 `app.admin-token` 設定），驗證失敗回傳 `401 UNAUTHORIZED`。
- **會員訂單路徑（`/orders/**`）**：需帶合法數值的 `X-Customer-Id` 標頭，解析後存入 request attribute `currentCustomerId`；缺少或格式錯誤回傳 `401 UNAUTHORIZED`。
- **訂單歸屬與會員狀態限制**：
  - 會員查詢、更新或取消訂單時，會比對訂單擁有者（`customerId`），非擁有者拋出例外並由 `GlobalExceptionHandler` 轉為 `403 FORBIDDEN`。
  - 一般會員透過 `/orders/{id}/status` 僅可將狀態更新為 `cancelled`，嘗試改為其他狀態會被拒絕（`409 CONFLICT`）。

## 訂單狀態流轉與庫存／額度機制

- **訂單狀態**：`pending_payment`、`paid`、`cancelled`、`completed`、`expired`。
- **下單與併發安全**：
  - 支援 `Idempotency-Key` 避免重複建立訂單。
  - 下單時對 `Product` 與 `CustomerProductQuota` 使用悲觀寫鎖（`PESSIMISTIC_WRITE`），檢查結單時間、庫存與每人累計限購（`perCustomerLimit`）。
- **取消與逾期過期**：
  - 訂單轉為 `cancelled` 或 `expired` 時，會回補商品庫存、扣回客戶已購額度，並寫入 `CustomerProductQuotaLog`（`STATUS_USER_CANCELLED`、`STATUS_ADMIN_CANCELLED`、`STATUS_EXPIRED`）。
  - 逾期訂單排程由 `OrderService.expireOverdueOrders()` 統一處理，避免重複排程造成庫存或額度不一致。

## 統一錯誤回應格式

由 `GlobalExceptionHandler` 統一包裝為：

```json
{
  "error": {
    "code": "ERROR_CODE",
    "message": "錯誤說明",
    "details": {}
  }
}