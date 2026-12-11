PreorderMeals 是一套基於 Java 17 與 Spring Boot 打造的高併發餐點預購系統，專為解決熱門商品預購時的「秒殺超賣」與「併發請求」問題而設計。

Language / Framework: Java 17, Spring Boot
Database: H2 (In-Memory Testing) / MySQL
ORM: Spring Data JPA / Hibernate
Testing: JUnit 5, Mockito, AssertJ

- **高併發秒殺防禦**：使用 JPA 悲觀鎖（`@Lock(LockModeType.PESSIMISTIC_WRITE)`）處理庫存與限購額度扣除，並透過併發測試驗證零超賣。
- **冪等性防護 (Idempotence)**：透過 `idempotencyKey` 機制與資料庫唯一索引，防止網路重試造成重複下單。
- **自動過期排程**：實作 `@Scheduled` 背景服務，定期清除未付款過期訂單並回補庫存與限購額度。
- **狀態轉移與權限控管**：以狀態流轉白名單控管訂單狀態變更，搭配 `AuthInterceptor` 分流驗證會員與管理員權限、檢查訂單歸屬，並由 `@RestControllerAdvice` 統一錯誤回應。

# 啟動專案
./mvnw spring-boot:run

# 或使用 Docker Compose 啟動（含 MySQL）
docker compose up -d --build

# 執行高併發測試
./mvnw test -Dtest=OrderConcurrencyTest