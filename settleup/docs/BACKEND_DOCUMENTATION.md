# SettleUp Backend Documentation

## 1. Project Architecture
SettleUp follows a layered Spring Boot architecture:
- **Controller Layer (`com.settleup.controller`)**: REST endpoints, request validation (`@Valid`), and `ApiResponse<T>` wrapping.
- **Service Layer (`com.settleup.service`)**: Transactional business logic, authorization checks, financial calculations (`BigDecimal`), and event notifications.
- **Repository Layer (`com.settleup.repository`)**: Spring Data JPA repositories and dynamic `Specification` queries.
- **Entity Layer (`com.settleup.entity`)**: JPA entities mapped to MySQL tables with foreign keys, unique constraints, and `DECIMAL(19,2)` monetary columns.
- **DTO Layer (`com.settleup.dto`)**: Immutable Java `record` request/response contracts.
- **Security & Exception Handling (`com.settleup.config`, `com.settleup.exception`)**: Stateless JWT authentication filter, BCrypt password hashing, and `@RestControllerAdvice` global exception handler.

## 2. Technology Stack
- **Java**: 21
- **Spring Boot**: 4.2.1 (WebMVC, Data JPA, Security, Validation, Mail)
- **Database**: MySQL 8 (`settleup`)
- **Authentication**: JWT via JJWT 0.13.0, BCrypt
- **OpenAPI / Swagger**: `springdoc-openapi-starter-webmvc-ui` 3.0.0 (`/swagger-ui.html`, `/v3/api-docs`)
- **PDF Generation**: OpenPDF 2.0.3
- **Testing**: JUnit 5, Mockito, Spring Boot Test (`MockMvc`)

## 3. Database Schema & Entity Relationships
Core and V2 tables:
- `users`: User accounts (`id`, `name`, `email` unique, `password` BCrypt hash).
- `settleup_groups`: Expense-sharing groups (`id`, `name`, `description`, `created_by` -> `users.id`).
- `group_members`: Group memberships (`id`, `group_id` -> `settleup_groups.id`, `user_id` -> `users.id`, `role` `ADMIN|MEMBER`).
- `expenses`: Group expenses (`id`, `description`, `amount DECIMAL(19,2)`, `currency`, `original_amount`, `exchange_rate`, `group_id`, `paid_by_user_id`, `created_by_user_id`, `category`, `split_type`).
- `expense_splits`: Per-participant shares (`id`, `expense_id`, `user_id`, `share_amount DECIMAL(19,2)`, `percentage`), unique constraint `uk_expense_split_user(expense_id, user_id)`.
- `settlements`: Recorded repayments (`id`, `group_id`, `paid_by_user_id`, `paid_to_user_id`, `created_by_user_id`, `amount DECIMAL(19,2)`, `status`, `note`, `idempotency_key`).
- `recurring_expenses` & `recurring_expense_participants`: Scheduled recurring expense definitions.
- `receipt_metadata`: Uploaded receipt file metadata linked to expenses.
- `currency_exchange_rates`: Exchange rates to base currency (`INR`).
- `notification_logs`: Email notification audit log (failures do not roll back financial transactions).

## 4. API Endpoints Summary
| Area | Method & Path | Auth / Role |
|---|---|---|
| Auth | `POST /api/auth/register`, `POST /api/auth/login` | Public |
| Users | `GET /api/users/me` | Authenticated |
| Groups | `POST /api/groups`, `GET /api/groups`, `GET /api/groups/{groupId}` | Authenticated / Member |
| Members | `POST /api/groups/{groupId}/members`, `DELETE /api/groups/{groupId}/members/{userId}` | Group `ADMIN` |
| Expenses | `POST /api/groups/{groupId}/expenses`, `GET /api/groups/{groupId}/expenses`, `GET /api/groups/{groupId}/expenses/paged`, `GET /api/groups/{groupId}/expenses/{expenseId}`, `PUT /api/groups/{groupId}/expenses/{expenseId}`, `DELETE /api/groups/{groupId}/expenses/{expenseId}` | Group Member (Edit/Delete: Creator or `ADMIN`) |
| Balances | `GET /api/groups/{groupId}/balances`, `GET /api/users/me/balances` | Group Member / Authenticated |
| Debts | `GET /api/groups/{groupId}/simplified-debts` | Group Member |
| Settlements | `POST /api/groups/{groupId}/settlements`, `GET /api/groups/{groupId}/settlements`, `GET /api/groups/{groupId}/settlements/paged` | Group Member |
| Analytics | `GET /api/groups/{groupId}/analytics` | Group Member |
| Categories & FX | `GET /api/categories`, `GET /api/currencies/rates`, `PUT /api/currencies/rates` | Authenticated |
| Receipts | `POST /api/groups/{groupId}/expenses/{expenseId}/receipt`, `GET /api/groups/{groupId}/expenses/{expenseId}/receipt` | Group Member |
| Recurring | `POST /api/groups/{groupId}/recurring-expenses`, `GET /api/groups/{groupId}/recurring-expenses`, `PATCH /api/groups/{groupId}/recurring-expenses/{recurringId}/deactivate` | Group Member |
| Reports | `GET /api/groups/{groupId}/reports/expenses.csv`, `settlements.csv`, `expenses.pdf` | Group Member |

## 5. Financial & Algorithmic Rules
- **Authentication Flow**: Client registers/logs in -> receives Bearer JWT -> `JwtAuthenticationFilter` validates token and sets `SecurityContextHolder`. Missing/invalid/expired tokens return `401 Unauthorized`; insufficient permissions return `403 Forbidden`.
- **Expense Splitting (`ExpenseSplitCalculator`)**:
  - `EQUAL`: Divides `amount` by `N` using `RoundingMode.DOWN` to 2 decimal places, then distributes leftover paise (`0.01`) deterministically to the first `remainder` participants. Sum always equals `amount`.
  - `EXACT`: Verifies `SUM(shareAmount) == amount`.
  - `PERCENTAGE`: Verifies `SUM(percentage) == 100.00` (no negative values), calculates shares with `RoundingMode.DOWN`, and distributes leftover paise so `SUM(shareAmount) == amount`.
- **Balance Calculation (`BalanceService`)**:
  - `Net Balance = (Total Paid - Total Share) + (Settlements Paid - Settlements Received)`.
  - Positive = `GETS_BACK`, Negative = `OWES`, Zero = `SETTLED`. Sum of all member net balances in a group is always `0.00`.
- **Debt Simplification (`DebtSimplificationService`)**:
  - Greedy matching of largest debtor with largest creditor using `BigDecimal`, producing suggested payments without modifying database records.
- **Settlement Processing (`SettlementService`)**:
  - Validates both users are group members, `paidBy != paidTo`, `amount > 0`, `amount <= min(|payerNet|, recipientNet)`, and enforces optional `Idempotency-Key` (`409 Conflict` on duplicate).
- **Error Responses**:
  - All errors return `ApiResponse` JSON: `{"success": false, "message": "...", "data": <optional field map>, "timestamp": "..."}`.

## 6. Startup & Environment Configuration
Required environment variable:
- `JWT_SECRET`: Base64-encoded 256+ bit HMAC key.
Optional environment variables:
- `MAIL_FROM`: Sender email address (default `noreply@settleup.local`).

Run tests and package on Windows:
```powershell
.\mvnw.cmd clean test
.\mvnw.cmd clean package
```
Run application:
```powershell
$env:JWT_SECRET="<base64-256bit-secret>"
.\mvnw.cmd spring-boot:run
```
Swagger UI is available at `http://localhost:8080/swagger-ui.html`.
