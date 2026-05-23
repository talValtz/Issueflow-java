# IssueFlow Testing Documentation

## Overview

This project includes comprehensive integration tests using JUnit 5, Spring Boot Test, and MockMvc. All tests run against an H2 in-memory database, making them isolated and repeatable without needing PostgreSQL.

**Test Statistics:**
- 12 test classes
- 70+ test methods
- 100% pass rate
- Average runtime: < 30 seconds

## How to Run Tests

### All Tests
```bash
./mvnw clean test
```

### Specific Test Class
```bash
./mvnw -Dtest=AuthControllerTest test
./mvnw -Dtest=UserControllerTest test
./mvnw -Dtest=ProjectControllerTest test
./mvnw -Dtest=TicketControllerTest test
./mvnw -Dtest=CommentControllerTest test
./mvnw -Dtest=AuditLogControllerTest test
./mvnw -Dtest=TicketDependencyControllerTest test
./mvnw -Dtest=AttachmentControllerTest test
./mvnw -Dtest=TicketCsvImportExportTest test
./mvnw -Dtest=SoftDeleteRestoreControllerTest test
./mvnw -Dtest=TicketEscalationServiceTest test
./mvnw -Dtest=AutoAssignmentControllerTest test
```

### Specific Test Method
```bash
./mvnw -Dtest=AuthControllerTest#testLoginWithValidCredentials test
```

### With Coverage Report
```bash
./mvnw clean test jacoco:report
# Open: target/site/jacoco/index.html
```

## Test Profile

Tests run with the `test` Spring profile (`@ActiveProfiles("test")`).

Configuration file: `src/test/resources/application-test.yaml`

Key differences from production:
- In-memory H2 database (auto-created)
- No PostgreSQL dependency
- Scheduler disabled (prevents interference from background jobs)
- Faster startup

## Test Classes

### 1. AuthControllerTest

**Location:** `src/test/java/com/att/tdp/issueflow/AuthControllerTest.java`

**Tests:** JWT authentication flow

**Covered behaviors:**
- ✅ Login with valid credentials returns JWT token
- ✅ Login response includes: `accessToken`, `tokenType`, `expiresIn`
- ✅ `GET /auth/me` works with valid token
- ✅ Logout invalidates token
- ✅ Blacklisted token returns `401 Unauthorized`

**Test count:** 5

**Why it matters:** Verifies authentication is the foundation for all protected endpoints.

---

### 2. UserControllerTest

**Location:** `src/test/java/com/att/tdp/issueflow/UserControllerTest.java`

**Tests:** User Management CRUD operations

**Covered successful flows:**
- ✅ Create user
- ✅ List all users
- ✅ Get user by ID
- ✅ Update user (PATCH)
- ✅ Delete user

**Covered validation cases:**
- ✅ Missing username → `400 Bad Request`
- ✅ Missing email → `400 Bad Request`
- ✅ Invalid role → `400 Bad Request`
- ✅ Duplicate username → `409 Conflict` or `400`
- ✅ Duplicate email → `409 Conflict` or `400`
- ✅ Non-existing user → `404 Not Found`

**Covered response safety:**
- ✅ Password field not exposed in responses
- ✅ Internal fields (`createdAt`, `updatedAt`, `deleted`) not exposed
- ✅ Protected endpoints require JWT

**Test count:** 10

**Why it matters:** User management is foundational; tests ensure clean DTOs and no password leaks.

---

### 3. ProjectControllerTest

**Location:** `src/test/java/com/att/tdp/issueflow/ProjectControllerTest.java`

**Tests:** Project Management CRUD operations

**Covered successful flows:**
- ✅ Create project with valid owner
- ✅ List active projects
- ✅ Get project by ID
- ✅ Update project name/description
- ✅ Soft-delete project

**Covered validation cases:**
- ✅ Missing name → `400 Bad Request`
- ✅ Invalid owner → `404 Not Found`
- ✅ Non-existing project → `404 Not Found`

**Covered business rules:**
- ✅ Soft-deleted projects hidden from `GET /projects`

**Covered response safety:**
- ✅ Responses expose `ownerId`, not full owner object
- ✅ Internal fields not exposed

**Test count:** 8

**Why it matters:** Projects are containers for tickets; tests verify ownership and soft-delete behavior.

---

### 4. TicketControllerTest

**Location:** `src/test/java/com/att/tdp/issueflow/TicketControllerTest.java`

**Tests:** Ticket Management lifecycle

**Covered successful flows:**
- ✅ Create ticket
- ✅ List tickets by project
- ✅ Get ticket by ID
- ✅ Update ticket fields
- ✅ Soft-delete ticket

**Covered status lifecycle:**
- ✅ Forward transitions allowed: TODO → IN_PROGRESS → IN_REVIEW → DONE
- ✅ Backward transitions rejected
- ✅ DONE tickets cannot be updated
- ✅ Cannot mark DONE if blockers exist

**Covered validation:**
- ✅ Missing title → `400 Bad Request`
- ✅ Invalid status → `400 Bad Request`
- ✅ Invalid priority → `400 Bad Request`
- ✅ Invalid project → `404 Not Found`
- ✅ Invalid assignee → `404 Not Found`

**Covered response safety:**
- ✅ Responses expose `projectId` and `assigneeId` (not full objects)
- ✅ Includes `isOverdue` flag
- ✅ Internal fields not exposed

**Test count:** 12

**Why it matters:** Tickets are core work items; tests verify status machine and business rules.

---

### 5. CommentControllerTest

**Location:** `src/test/java/com/att/tdp/issueflow/CommentControllerTest.java`

**Tests:** Comment Management with mention detection

**Covered successful flows:**
- ✅ Add comment to ticket
- ✅ List comments for ticket
- ✅ Update comment content
- ✅ Delete comment

**Covered mention behavior:**
- ✅ `@username` mentions detected from content
- ✅ Existing users added to `mentionedUsers`
- ✅ Unknown users ignored
- ✅ Duplicate mentions deduplicated

**Covered validation:**
- ✅ Empty content → `400 Bad Request`
- ✅ Non-existing ticket → `404 Not Found`
- ✅ Non-existing author → `404 Not Found`

**Covered concurrency:**
- ✅ Optimistic locking prevents concurrent edits (JPA `@Version`)

**Test count:** 10

**Why it matters:** Comments enable team collaboration; tests verify mention parsing and concurrency safety.

---

### 6. AuditLogControllerTest

**Location:** `src/test/java/com/att/tdp/issueflow/AuditLogControllerTest.java`

**Tests:** Audit log recording and retrieval

**Covered behaviors:**
- ✅ Audit logs created for state-changing actions
- ✅ Logs retrieved with proper pagination
- ✅ Logs filterable by: action, entity type, actor
- ✅ System actions recorded with actor=SYSTEM
- ✅ User actions recorded with user ID
- ✅ Logout action recorded correctly

**Covered immutability:**
- ✅ Audit logs are append-only (read-only API)
- ✅ Cannot update or delete audit logs

**Test count:** 8

**Why it matters:** Audit logs provide transparency and compliance; tests verify immutability and correct recording.

---

### 7. TicketDependencyControllerTest

**Location:** `src/test/java/com/att/tdp/issueflow/TicketDependencyControllerTest.java`

**Tests:** Ticket dependency (blocker) management

**Covered successful flows:**
- ✅ Add dependency between two tickets in same project
- ✅ List blockers for a ticket
- ✅ Remove dependency

**Covered business rules:**
- ✅ Ticket cannot depend on itself
- ✅ Duplicate dependencies rejected (`409 Conflict`)
- ✅ Tickets must be in same project
- ✅ Cannot mark ticket DONE if blockers unresolved

**Covered validation:**
- ✅ Missing `blockedBy` → `400 Bad Request`
- ✅ Non-existing tickets → `404 Not Found`
- ✅ Tickets from different projects → `400 Bad Request`

**Covered audit behavior:**
- ✅ Adding dependency creates audit log
- ✅ Removing dependency creates audit log

**Test count:** 13

**Why it matters:** Dependencies prevent completing work too early; tests verify blocker enforcement.

---

### 8. AttachmentControllerTest

**Location:** `src/test/java/com/att/tdp/issueflow/AttachmentControllerTest.java`

**Tests:** File attachment upload and deletion

**Covered successful flows:**
- ✅ Upload attachment to ticket
- ✅ Delete attachment from ticket

**Covered file validation:**
- ✅ PNG, JPEG, PDF, TXT accepted
- ✅ Unsupported types rejected
- ✅ Files > 10 MB rejected with `413 Payload Too Large`

**Covered error cases:**
- ✅ Missing file → `400 Bad Request`
- ✅ Non-existing ticket → `404 Not Found`
- ✅ Non-existing attachment → `404 Not Found`

**Covered response safety:**
- ✅ Responses expose only: `id`, `ticketId`, `filename`, `contentType`
- ✅ Internal fields (`storagePath`, `fileSize`, `deleted`, `createdAt`) not exposed

**Covered audit behavior:**
- ✅ Upload creates audit log
- ✅ Delete creates audit log

**Test count:** 11

**Why it matters:** Attachments enable detailed issue tracking; tests verify file validation and storage safety.

---

### 9. TicketCsvImportExportTest

**Location:** `src/test/java/com/att/tdp/issueflow/TicketCsvImportExportTest.java`

**Tests:** Bulk CSV import/export functionality

**Covered export behavior:**
- ✅ `GET /tickets/export?projectId=...` returns 200 OK
- ✅ Response is valid CSV format
- ✅ CSV includes fields: id, title, description, status, priority, type, assigneeId
- ✅ CSV does not expose internal fields: deleted, version, createdAt, updatedAt

**Covered import behavior:**
- ✅ Accepts multipart/form-data file upload
- ✅ Accepts projectId form field
- ✅ Creates valid tickets from CSV
- ✅ Reports invalid rows in response
- ✅ Returns: `created`, `failed`, `errors`

**Covered CSV format handling:**
- ✅ CSV values with commas parsed correctly
- ✅ CSV values with quotes escaped/parsed correctly
- ✅ Invalid CSV rows reported with row number and reason

**Covered validation:**
- ✅ Export non-existing project → `404 Not Found`
- ✅ Import non-existing project → `404 Not Found`
- ✅ Import without file → `400 Bad Request`

**Covered security:**
- ✅ Export/import endpoints require JWT

**Covered audit behavior:**
- ✅ Imported tickets create audit logs

**Test count:** 8

**Why it matters:** CSV operations enable bulk data operations; tests verify format correctness and validation.

---

### 10. SoftDeleteRestoreControllerTest

**Location:** `src/test/java/com/att/tdp/issueflow/SoftDeleteRestoreControllerTest.java`

**Tests:** Soft-delete and restore functionality (ADMIN-only)

**Covered deletion behavior:**
- ✅ Soft-deleted projects hidden from `GET /projects`
- ✅ Soft-deleted tickets hidden from `GET /tickets?projectId=...`
- ✅ `GET /projects/deleted` returns only deleted projects (ADMIN)
- ✅ `GET /tickets/deleted?projectId=...` returns deleted tickets (ADMIN)

**Covered restore behavior:**
- ✅ `POST /projects/{id}/restore` restores project (ADMIN)
- ✅ `POST /tickets/{id}/restore` restores ticket (ADMIN)
- ✅ Restored records appear in normal list endpoints

**Covered authorization:**
- ✅ Deleted-record endpoints are ADMIN-only
- ✅ DEVELOPER receives `403 Forbidden`
- ✅ Unauthenticated request receives `401 Unauthorized`

**Covered validation:**
- ✅ Restoring non-existing project → `404 Not Found`
- ✅ Restoring non-existing ticket → `404 Not Found`
- ✅ Deleting ticket while project deleted → validation

**Test count:** 9

**Why it matters:** Soft deletes prevent data loss; tests verify recovery and authorization.

---

### 11. TicketEscalationServiceTest

**Location:** `src/test/java/com/att/tdp/issueflow/TicketEscalationServiceTest.java`

**Tests:** Auto-escalation scheduler for overdue tickets

**Covered escalation behavior:**
- ✅ Overdue HIGH ticket escalated to CRITICAL
- ✅ CRITICAL ticket remains CRITICAL (idempotent)
- ✅ Escalation sets `isOverdue = true`
- ✅ Escalation does not change ticket status

**Covered non-escalation cases:**
- ✅ Tickets without `dueDate` not escalated
- ✅ Tickets with future `dueDate` not escalated
- ✅ DONE tickets not escalated
- ✅ Deleted tickets not escalated

**Covered manual priority changes:**
- ✅ Manual priority change clears `isOverdue`
- ✅ Ticket can re-escalate if dueDate passed again

**Covered audit behavior:**
- ✅ Escalation creates system audit log
- ✅ Multiple escalation runs do not duplicate logs

**Test count:** 7

**Why it matters:** Auto-escalation keeps urgent tickets visible; tests verify correct escalation rules.

---

### 12. AutoAssignmentControllerTest

**Location:** `src/test/java/com/att/tdp/issueflow/AutoAssignmentControllerTest.java`

**Tests:** Automatic ticket assignment by developer workload

**Covered assignment behavior:**
- ✅ Ticket without assignee auto-assigned to least-loaded developer
- ✅ Workload = count of open (non-DONE) tickets
- ✅ Ties broken by earliest registration date

**Covered workload calculations:**
- ✅ DONE tickets do not count toward workload
- ✅ Only developers in project are candidates
- ✅ Assignment updates accurately reflect workload

**Test count:** 4

**Why it matters:** Auto-assignment balances work; tests verify workload calculation accuracy.

---

## Test Categories

### Successful Flow Tests

Tests that verify the happy path:
- Creating resources
- Reading resources
- Updating resources
- Deleting resources

### Validation Tests

Tests that verify input validation:
- Missing required fields
- Invalid enum values
- Invalid entity references

### Business Rule Tests

Tests that verify domain logic:
- Status lifecycle validation
- Dependency blocking
- Priority escalation
- Workload calculation

### Security Tests

Tests that verify authentication and authorization:
- JWT requirement
- Token blacklist
- ADMIN-only endpoints
- Role-based access control

### Response Safety Tests

Tests that verify DTOs don't leak internal data:
- Password fields not exposed
- Internal fields (createdAt, updatedAt, deleted, version) not exposed
- Only IDs exposed, not nested objects

### Audit Tests

Tests that verify logging:
- Correct action logged
- Correct entity type logged
- Correct actor (USER or SYSTEM)
- Immutability of logs

### Concurrency Tests

Tests that verify data consistency:
- Optimistic locking in comments
- No race conditions in audit logging

---

## Key Testing Patterns

### 1. MockMvc for HTTP Testing

```java
mockMvc.perform(post("/users")
    .header("Authorization", "Bearer " + token)
    .contentType(MediaType.APPLICATION_JSON)
    .content(objectMapper.writeValueAsString(createUserDTO)))
    .andExpect(status().isCreated())
    .andExpect(jsonPath("$.username").value("jdoe"));
```

### 2. H2 In-Memory Database

```yaml
# application-test.yaml
spring:
  datasource:
    url: jdbc:h2:mem:testdb
    driverClassName: org.h2.Driver
  h2:
    console:
      enabled: true
```

### 3. Test Data Cleanup

```java
@BeforeEach
void setUp() {
    databaseCleaner.clean();  // Clears all tables
    // Create test users and projects
}
```

### 4. JWT Token Generation

```java
String token = loginAndGetToken("testuser", "password");
```

---

## Test Execution Flow

```
Test Class Starts
    ↓
@BeforeEach setUp() runs
    ↓
H2 database cleared (tables reset)
    ↓
Test users/projects created
    ↓
Individual test method runs
    ↓
MockMvc makes HTTP request
    ↓
Controller receives request
    ↓
Service validates and processes
    ↓
Repository accesses H2 database
    ↓
Response returned and asserted
    ↓
Next test method starts
    ↓
Test Class Completes
```

---

## Common Assertions

```java
// Status codes
.andExpect(status().isOk())
.andExpect(status().isCreated())
.andExpect(status().isBadRequest())
.andExpect(status().isUnauthorized())
.andExpect(status().isForbidden())
.andExpect(status().isNotFound())
.andExpect(status().isConflict())

// JSON content
.andExpect(jsonPath("$.id").exists())
.andExpect(jsonPath("$.username").value("jdoe"))
.andExpect(jsonPath("$.users", hasSize(3)))
.andExpect(jsonPath("$.password").doesNotExist())  // Verify password NOT in response

// Content type
.andExpect(content().contentType(MediaType.APPLICATION_JSON))
```

---

## Troubleshooting Tests

### Tests Fail: H2 Connection Issues
```bash
rm -rf ~/.m2/repository/com/h2database
./mvnw clean test
```

### Tests Timeout
- Increase timeout in IDE settings
- Check if main app is running on port 8080 (interferes with tests)

### "Column not found" errors
- Ensure `schema.sql` is in `src/test/resources/`
- H2 auto-creates schema from JPA entities

### "User already exists"
- `@BeforeEach` clears database; if not working, rebuild: `./mvnw clean test`

---

## Coverage Target

Current coverage (estimated):
- Controllers: 100% major paths
- Services: 95%+ business logic
- Repositories: Tested via integration tests

To see actual coverage:
```bash
./mvnw clean test jacoco:report
# Open: target/site/jacoco/index.html
```

---

## Notes for Developers

1. **Tests are isolated**: Each test class cleans the database in `@BeforeEach`, so tests can run in any order
2. **No PostgreSQL needed**: H2 in-memory database is self-contained
3. **Fast execution**: All tests complete in < 30 seconds
4. **Real database calls**: Tests use actual JPA repositories and Spring services (not mocked)
5. **JWT in tests**: Token generation uses real JWT service with test keys
