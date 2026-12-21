# SettleUp Backend Architecture & API Documentation

## 1. Project Architecture & Tech Stack
- **Language / Runtime**: Java 21
- **Framework**: Spring Boot 4.2.1 (Spring WebMVC, Spring Data JPA / Hibernate, Spring Security, Spring Validation, Spring Mail, Spring Scheduling)
- **Authentication**: Stateless JWT (`io.jsonwebtoken:jjwt-*` 0.13.0) + BCrypt password hashing
- **Database**: MySQL 8 (`settleup`)
- **API Docs**: Springdoc OpenAPI 3.0.0 (`/swagger-ui/index.html`, `/v3/api-docs`)
- **Reports**: OpenPDF 2.0.3 (PDF) & UTF-8 CSV
- **Testing**: JUnit 5, Mockito, Spring Boot Test (`MockMvc`)

### Layered Structure (`com.settleup`)
- `config`: `SecurityConfig`, `JwtAuthenticationFilter`, `PasswordConfig`, `OpenApiConfig`
- `controller`: REST endpoints returning `ResponseEntity<ApiResponse<T>>`
- `service`: Business logic, `@Transactional` boundaries, `ExpenseSplitCalculator`, `BalanceService`, `DebtSimplificationService`, `SettlementService`, `RecurringExpenseService`, `ReceiptService`, `AnalyticsService`, `ReportService`, `NotificationService`, `CurrencyService`
- `repository`: Spring Data JPA & `JpaSpecificationExecutor` repositories
- `entity`: JPA entities (`users`, `settleup_groups`, `group_members`, `expenses`, `expense_splits`, `settlements`, `recurring_expenses`, `recurring_expense_participants`, `receipts`, `notification_logs`, `currency_exchange_rates`)
- `dto`: Java `record` request/response DTOs and `ApiResponse<T>` / `PagedResponse<T>`
- `exception`: `GlobalExceptionHandler` (`@RestControllerAdvice`)

## 2. Authentication & Security Flow
1. `POST /api/auth/register` hashes password with BCrypt and creates a `User`.
2. `POST /api/auth/login` authenticates via `AuthenticationManager` and issues a signed JWT.
3. Protected endpoints require `Authorization: Bearer <token>`.
4. `JwtAuthenticationFilter` validates the token and populates `SecurityContextHolder`.
5. `SecurityConfig` permits `/api/auth/**`, `/error`, `/swagger-ui/**`, `/v3/api-docs/**` and enforces `401 Unauthorized` / `403 Forbidden` JSON `ApiResponse` payloads.

## 3. Financial Engine Rules
- **Precision**: All monetary values use `BigDecimal` (`DECIMAL(19,2)` in base `INR`).
- **Equal Split**: Divides in integer paise; leftover paise distributed deterministically (`+1` paisa to first `remainder` participants).
- **Exact Split**: Validates `SUM(shareAmount) == expense.amount`.
- **Percentage Split**: Validates `SUM(percentage) == 100` and distributes rounding differences via largest-remainder (Hamilton) method so `SUM(shareAmount) == expense.amount`.
- **Balance Calculation**:
  `netBalance = (totalPaid - totalShare) + (settlementsPaid - settlementsReceived)`
  - `netBalance > 0`: `GETS_BACK`
  - `netBalance < 0`: `OWES`
  - `netBalance == 0`: `SETTLED`
  - Group net balances always sum to `0.00`.
- **Greedy Debt Simplification**: Uses max-heaps of creditors and debtors, matching largest debtor with largest creditor without mutating persisted records.
- **Settlements**: Validates group membership, non-self-payment, idempotency (`Idempotency-Key` header or `idempotencyKey` field), and `amount <= min(|payerNet|, recipientNet)`.

## 4. API Endpoints Summary
- **Auth**: `POST /api/auth/register`, `POST /api/auth/login`
- **Users**: `GET /api/users/me`, `GET /api/users/me/balances`
- **Groups**: `POST /api/groups`, `GET /api/groups`, `GET /api/groups/{groupId}`, `POST /api/groups/{groupId}/members`, `DELETE /api/groups/{groupId}/members/{userId}`
- **Expenses**: `POST /api/groups/{groupId}/expenses`, `GET /api/groups/{groupId}/expenses`, `GET /api/groups/{groupId}/expenses/paged`, `GET /api/groups/{groupId}/expenses/{expenseId}`, `PUT /api/groups/{groupId}/expenses/{expenseId}`, `DELETE /api/groups/{groupId}/expenses/{expenseId}`
- **Balances & Debts**: `GET /api/groups/{groupId}/balances`, `GET /api/groups/{groupId}/simplified-debts`
- **Settlements**: `POST /api/groups/{groupId}/settlements`, `GET /api/groups/{groupId}/settlements`, `GET /api/groups/{groupId}/settlements/paged`
- **V2 Features**:
  - `GET /api/categories`
  - `GET /api/currencies/rates`, `PUT /api/currencies/rates`
  - `POST /api/groups/{groupId}/recurring-expenses`, `GET /api/groups/{groupId}/recurring-expenses`, `PATCH /api/groups/{groupId}/recurring-expenses/{id}/deactivate`
  - `POST /api/groups/{groupId}/expenses/{expenseId}/receipt`, `GET /api/groups/{groupId}/expenses/{expenseId}/receipt`
  - `GET /api/groups/{groupId}/analytics`
  - `GET /api/groups/{groupId}/reports/expenses.csv`, `GET /api/groups/{groupId}/reports/expenses.pdf`, `GET /api/groups/{groupId}/reports/settlements.csv`

## 5. Startup & Environment Configuration
Set `JWT_SECRET` (Base64-encoded 256+ bit key) in your environment before running:
```powershell
$env:JWT_SECRET="<base64-encoded-256-bit-secret>"
.\mvnw.cmd spring-boot:run
```
Run tests & build package:
```powershell
.\mvnw.cmd clean test
.\mvnw.cmd clean package
```
