PreorderMeals 是一套基於 Java 17 與 Spring Boot 3 打造的高併發餐點預購系統，專為解決熱門商品預購時的「秒殺超賣」與「併發請求」問題而設計。

Language / Framework: Java 17, Spring Boot 3
Database: H2 (In-Memory Testing) / MySQL
ORM: Spring Data JPA / Hibernate
Testing: JUnit 5, Mockito, AssertJ

高併發秒殺防禦：使用 JPA 悲觀鎖 (@Lock(LockModeType.PESSIMISTIC_WRITE)) 解決併發扣庫存問題，經壓力測試驗證零超賣。
冪等性防護 (Idempotence)：透過 idempotencyKey 機制與資料庫唯一索引，防止網路重試造成重複下單。
自動過期排程：實作 @Scheduled 背景服務，每分鐘自動清除未付款過期訂單並回補庫存。
狀態轉移控管：採用白名單機制控管訂單狀態，並搭配全域例外處理器 (@RestControllerAdvice) 統一錯誤回應。

GET /products - 查詢商品列表
POST /orders - 建立預購訂單
GET /orders/{id} - 查詢單筆訂單
PATCH /orders/{id}/cancel - 取消訂單

# 啟動專案
./mvnw spring-boot:run

# 執行高併發併發測試
./mvnw test -Dtest=OrderConcurrencyTest
