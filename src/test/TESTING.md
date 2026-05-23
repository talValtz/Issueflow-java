# Testing

This project includes automated tests for the IssueFlow backend APIs.

The tests are written with:

- JUnit 5
- Spring Boot Test
- MockMvc
- H2 in-memory database for test execution

The goal of the tests is to verify both successful API flows and important failure cases, including validation, authentication, authorization, business rules, soft delete behavior, and response safety.

---

## How to run tests

Run all tests:

```bash
./mvnw clean test
```

Run a specific test class:

```bash
./mvnw -Dtest=AuthControllerTest test
```

```bash
./mvnw -Dtest=UserControllerTest test
```

```bash
./mvnw -Dtest=ProjectControllerTest test
```

```bash
./mvnw -Dtest=TicketControllerTest test
```

---

## Test profile

Tests run with the `test` Spring profile.

The test profile uses an H2 in-memory database, so the tests do not depend on a local PostgreSQL database.

Relevant file:

```text
src/test/resources/application-test.yaml
```

This makes the tests isolated and repeatable.

---

## Authentication tests

`AuthControllerTest` verifies the JWT authentication flow.

### Covered behavior

- Login with valid username and password returns a JWT access token.
- The login response includes:
  - `accessToken`
  - `tokenType`
  - `expiresIn`
- `GET /auth/me` works when a valid token is provided.
- Logout invalidates the token.
- After logout, the same token can no longer access protected endpoints.

### Why this matters

These tests verify that the authentication flow works end-to-end and that protected endpoints depend on a valid JWT token.

---

## User management tests

`UserControllerTest` verifies the User Management API.

### Covered successful flows

- Create a new user.
- Fetch all users.
- Fetch a user by id.
- Update a user's full name and role.
- Delete a user.

### Covered validation and error cases

- Missing username returns `400 Bad Request`.
- Missing email returns `400 Bad Request`.
- Invalid role returns `400 Bad Request`.
- Duplicate username returns a client error.
- Duplicate email returns a client error.
- Fetching a non-existing user returns `404 Not Found`.
- Updating a non-existing user returns `404 Not Found`.
- Deleting a non-existing user returns `404 Not Found`.

### Covered security and response-safety cases

- User responses must not expose the `password` field.
- User responses must not expose internal fields such as:
  - `createdAt`
  - `updatedAt`
  - `deleted`
- Protected user endpoints require authentication.

### Why this matters

The User Management tests verify not only that the API works, but also that sensitive data is not exposed.

During development, these tests helped identify and fix issues such as:

- Returning the `User` entity directly instead of a safe `UserDTO`.
- Exposing encrypted passwords in API responses.
- Missing validation for required fields.
- Accepting duplicate usernames or emails.
- Missing `PATCH /users/{id}` support.
- Incorrect validation annotation usage on enum fields.
- Security configuration allowing protected endpoints without a JWT token.

---

## Project management tests

`ProjectControllerTest` verifies the Project Management API.

### Covered successful flows

- Create a new project.
- Fetch all active projects.
- Fetch a project by id.
- Update a project's name and description.
- Soft-delete a project.

### Covered validation and error cases

- Creating a project without a name returns `400 Bad Request`.
- Creating a project with an invalid owner id returns `404 Not Found`.
- Fetching a non-existing project returns `404 Not Found`.
- Fetching a soft-deleted project returns `404 Not Found`.

### Covered security and response-safety cases

- Project responses expose `ownerId`, not the full owner object.
- Project responses do not expose internal fields such as:
  - `deleted`
  - `createdAt`
  - `updatedAt`
- Project endpoints require authentication.

### Why this matters

Projects are top-level containers for tickets, so these tests verify that projects are created only with a valid owner and that soft-deleted projects are hidden from normal API responses.

---

## Ticket management tests

`TicketControllerTest` verifies the Ticket Management API.

### Covered successful flows

- Create a ticket.
- Fetch a ticket by id.
- Fetch all tickets belonging to a project using:

```http
GET /tickets?projectId=...
```

- Update ticket fields.
- Soft-delete a ticket.

### Covered validation and error cases

- Creating a ticket without a title returns `400 Bad Request`.
- Creating a ticket with an invalid status returns `400 Bad Request`.
- Creating a ticket with an invalid priority returns `400 Bad Request`.
- Creating a ticket with an invalid type returns `400 Bad Request`.
- Creating a ticket with an invalid project id returns `404 Not Found`.
- Creating a ticket with an invalid assignee id returns `404 Not Found`.

### Covered business-rule cases

- Ticket status can move forward in the lifecycle:
  - `TODO`
  - `IN_PROGRESS`
  - `IN_REVIEW`
  - `DONE`
- Backward status transitions are rejected.
- A ticket cannot be updated after it reaches `DONE`.
- A soft-deleted ticket is no longer returned by regular GET endpoints.

### Covered security and response-safety cases

- Ticket responses expose `projectId` and `assigneeId`, not nested `project` or `assignee` objects.
- Ticket responses include `isOverdue`.
- Ticket responses do not expose internal fields such as:
  - `deleted`
  - `version`
  - `createdAt`
  - `updatedAt`
- Ticket endpoints require authentication.

### Why this matters

Tickets are the core work items of the system.

These tests verify the main ticket lifecycle, validation rules, soft-delete behavior, and response shape.

---

## CSV import/export tests

Ticket CSV import/export should verify the following behavior:

### Export

`GET /tickets/export?projectId=...`

Expected behavior:

- Returns `200 OK`.
- Returns a CSV response.
- The CSV contains the expected fields:
  - `id`
  - `title`
  - `description`
  - `status`
  - `priority`
  - `type`
  - `assigneeId`
- The CSV does not expose internal fields such as:
  - `deleted`
  - `version`
  - `createdAt`
  - `updatedAt`

### Import

`POST /tickets/import`

Expected behavior:

- Accepts a CSV file using `multipart/form-data`.
- Accepts `projectId` as a form field.
- Creates valid tickets from the CSV file.
- Reports invalid CSV rows in the response.
- Returns a response containing:
  - `created`
  - `failed`
  - `errors`

---

## What the tests helped improve

The tests were also used as a debugging tool during development.

Some initial test failures exposed implementation gaps such as:

- Returning entity objects directly instead of safe DTOs.
- Exposing encrypted passwords in API responses.
- Accepting duplicate usernames or emails.
- Missing validation for required fields.
- Returning database constraint exceptions instead of clean `400 Bad Request` responses.
- Missing support for `PATCH /users/{id}`.
- Incorrect validation annotation usage on enum fields.
- Security configuration allowing protected endpoints without a JWT token.
- Returning internal fields that should not be part of the public API response.

These issues were fixed by improving:

- DTOs
- Validation
- Service-layer checks
- Controller methods
- Security configuration
- API response structure

---

## Manual API testing

In addition to automated tests, the APIs were manually tested using Postman.

Postman was used to verify:

- JWT login flow.
- Saving and reusing the access token.
- Creating users.
- Creating projects.
- Creating and updating tickets.
- Checking invalid ticket status transitions.
- Checking that DONE tickets cannot be updated.
- Soft-delete behavior.
- CSV export/import behavior.

Manual Postman testing was useful during development, while automated tests are used to keep the project stable and repeatable.

---

## Notes

The tests focus on API behavior and expected responses rather than implementation details.

They are intended to make sure that future changes do not break:

- Authentication
- Validation
- Business rules
- Soft-delete behavior
- Response safety
- Core CRUD operations


## Comment management tests

`CommentControllerTest` verifies the Comment Management API.

Covered successful flows:
- Add a comment to a ticket.
- Fetch all comments for a ticket.
- Update comment content.
- Delete a comment.

Covered validation and error cases:
- Adding a comment to a non-existing ticket returns `404 Not Found`.
- Adding a comment with a non-existing author returns `404 Not Found`.
- Empty comment content returns `400 Bad Request`.
- Missing author/content returns `400 Bad Request`.
- Updating a non-existing comment returns `404 Not Found`.
- Updating a comment through the wrong ticket id returns `404 Not Found`.
- Deleted comments cannot be updated or deleted again.

Covered mention behavior:
- Mentions such as `@jdoe` are detected from the comment content.
- Existing mentioned users are returned in `mentionedUsers`.
- Unknown mentioned users are ignored.
- Duplicate mentions are returned only once.

Covered security and response-safety cases:
- Comment endpoints require JWT authentication.
- Comment responses expose `ticketId` and `authorId`, not nested ticket or author objects.
- Comment responses do not expose internal fields such as `deleted`, `version`, `createdAt`, or `updatedAt`.

Covered concurrency case:
- Two simultaneous edits of the same comment are blocked using JPA optimistic locking with `@Version`.


## Audit log tests

`AuditLogControllerTest` verifies the Audit Log feature.

### Covered successful flows

- State-changing actions create audit log records.
- Creating, updating, and deleting a project creates audit logs.
- Creating, updating, and deleting a ticket creates audit logs.
- Creating, updating, and deleting a comment creates audit logs.
- Logout creates an audit log record.
- Audit logs can be retrieved using:

```http
GET /audit-logs
```

### Covered filtering behavior

The audit log endpoint supports filtering by:

- `entityType`
- `entityId`
- `action`
- `actor`

Example requests:

```http
GET /audit-logs?entityType=TICKET
```

```http
GET /audit-logs?action=UPDATE
```

```http
GET /audit-logs?entityId=<entity-id>
```

```http
GET /audit-logs?actor=USER
```

### Covered security cases

- `GET /audit-logs` requires JWT authentication.
- Calling the audit log endpoint without a token returns `401 Unauthorized`.

### Why this matters

Audit logs provide a persistent, append-only history of state-changing actions in the system.

The tests verify that important actions are recorded with:

- `action`
- `entityType`
- `entityId`
- `performedBy`
- `actor`
- `timestamp`

This helps ensure transparency and traceability for project, ticket, comment, and authentication-related changes.

---

## Ticket dependency tests

`TicketDependencyControllerTest` verifies the Ticket Dependencies feature.

### Covered successful flows

- Add a dependency between two tickets in the same project.
- List all tickets that block a given ticket.
- Remove an existing dependency.
- After removing a dependency, it no longer appears in the dependency list.

### Covered validation and error cases

- Missing `blockedBy` returns `400 Bad Request`.
- Adding a dependency for a non-existing ticket returns `404 Not Found`.
- Adding a dependency with a non-existing blocker ticket returns `404 Not Found`.
- Adding a dependency between tickets from different projects returns `400 Bad Request`.
- A ticket cannot depend on itself.
- Adding the same dependency twice returns `409 Conflict`.
- Removing a non-existing dependency returns `404 Not Found`.

### Covered security cases

- Dependency endpoints require JWT authentication.
- Calling dependency endpoints without a token returns `401 Unauthorized`.

Covered endpoints:

```http
POST /tickets/{ticketId}/dependencies
```

```http
GET /tickets/{ticketId}/dependencies
```

```http
DELETE /tickets/{ticketId}/dependencies/{blockerId}
```

### Covered business-rule cases

The tests verify the blocker rule:

- A ticket cannot transition to `DONE` if it has unresolved blockers.
- A ticket can transition to `DONE` if all blocker tickets are already `DONE`.
- Removing a dependency allows the blocked ticket to transition to `DONE`.

### Covered audit behavior

- Adding a ticket dependency creates an audit log with:

```text
CREATE / TICKET_DEPENDENCY
```

- Removing a ticket dependency creates an audit log with:

```text
DELETE / TICKET_DEPENDENCY
```

### Why this matters

Ticket dependencies are part of the ticket lifecycle.  
These tests ensure that dependency rules are enforced and that blocked tickets cannot be completed before their blockers are resolved.

---

## Latest full test result

After implementing Comment Management, Audit Logs, and Ticket Dependencies, the full automated test suite was executed successfully using:

```bash
./mvnw clean test
```

The tests passed successfully, confirming that the implemented features work together and that the new logic did not break the existing API behavior.

## Attachment management tests

`AttachmentControllerTest` verifies the Attachment Management API.

Covered successful flows:
- Upload an attachment to a ticket.
- Delete an attachment from a ticket.

Covered validation and error cases:
- PNG, JPEG, PDF, and TXT files are accepted.
- Unsupported content types are rejected.
- Files larger than 10 MB are rejected.
- Missing file upload returns `400 Bad Request`.
- Uploading to a non-existing ticket returns `404 Not Found`.
- Deleting a non-existing attachment returns `404 Not Found`.
- Deleting an attachment through the wrong ticket id returns `404 Not Found`.

Covered security cases:
- Attachment endpoints require JWT authentication.
- Uploading or deleting attachments without a token returns `401 Unauthorized`.

Covered response-safety cases:
- Attachment responses expose only public fields:
  - `id`
  - `ticketId`
  - `filename`
  - `contentType`
- Attachment responses do not expose internal fields such as:
  - `storagePath`
  - `fileSize`
  - `deleted`
  - `createdAt`

Covered audit behavior:
- Uploading an attachment creates an audit log with `CREATE / ATTACHMENT`.
- Deleting an attachment creates an audit log with `DELETE / ATTACHMENT`.

Latest result:
`AttachmentControllerTest` passed successfully with `Tests run: 11, Failures: 0, Errors: 0`.


## Ticket CSV import/export tests

`TicketCsvImportExportTest` verifies the Ticket Export and Import feature.

Covered successful flows:
- Export all tickets for a project to a CSV file.
- Import tickets from a CSV file into a target project.
- Return an import summary with `created`, `failed`, and `errors`.

Covered CSV format behavior:
- The exported CSV includes the required fields:
  - `id`
  - `title`
  - `description`
  - `status`
  - `priority`
  - `type`
  - `assigneeId`
- CSV values with commas are handled correctly.
- CSV values with quotes are handled correctly.
- Imported CSV rows with commas and quotes inside field values are parsed correctly.

Covered validation and error cases:
- Exporting tickets for a non-existing project returns `404 Not Found`.
- Importing tickets into a non-existing project returns `404 Not Found`.
- Importing without a file returns `400 Bad Request`.
- Invalid CSV rows are counted as failed and returned in the `errors` list.

Covered security cases:
- Export and import endpoints require JWT authentication.
- Calling export/import without a token returns `401 Unauthorized`.

Covered audit behavior:
- Imported tickets create audit logs with `IMPORT / TICKET`.

Latest result:
`TicketCsvImportExportTest` passed successfully with `Tests run: 8, Failures: 0, Errors: 0`.


## Soft delete and restore tests

`SoftDeleteRestoreControllerTest` verifies the soft-delete and restore behavior for projects and tickets.

Covered successful flows:
- Soft-deleted projects are hidden from standard `GET /projects` responses.
- Soft-deleted tickets are hidden from standard `GET /tickets?projectId=...` responses.
- `GET /projects/deleted` returns only deleted projects.
- `GET /tickets/deleted?projectId=...` returns only deleted tickets for the given project.
- `POST /projects/{id}/restore` restores a soft-deleted project.
- `POST /tickets/{id}/restore` restores a soft-deleted ticket.

Covered authorization behavior:
- Deleted-record listing and restore endpoints are ADMIN-only.
- A DEVELOPER receives `403 Forbidden`.
- A request without a JWT receives `401 Unauthorized`.

Covered validation and error cases:
- Restoring a non-existing project returns `404 Not Found`.
- Restoring a non-existing ticket returns `404 Not Found`.
- Listing deleted tickets for a non-existing project returns `404 Not Found`.
- Restoring a deleted ticket while its project is still deleted returns `400 Bad Request`.

Covered audit behavior:
- Restoring a project creates an audit log with `RESTORE / PROJECT`.
- Restoring a ticket creates an audit log with `RESTORE / TICKET`.

Latest result:
`SoftDeleteRestoreControllerTest` passed successfully with `Tests run: 9, Failures: 0, Errors: 0`.

## Ticket auto-escalation tests

`TicketEscalationServiceTest` verifies the automatic ticket priority escalation feature.

Covered successful flows:
- An overdue `LOW` priority ticket is escalated to `MEDIUM`.
- An overdue `MEDIUM` priority ticket is escalated to `HIGH`.
- An overdue `HIGH` priority ticket is escalated to `CRITICAL`.
- When a ticket reaches `CRITICAL`, `isOverdue` is set to `true`.
- A `CRITICAL` overdue ticket remains `CRITICAL` and is not escalated further.

Covered constraint cases:
- Tickets without a `dueDate` are not escalated.
- Tickets with a future `dueDate` are not escalated.
- Tickets with status `DONE` are not escalated.
- Soft-deleted tickets are not escalated.
- Escalation does not change the ticket status.
- Escalation is idempotent for `CRITICAL` tickets.

Covered manual-update behavior:
- A manual priority change through `PATCH /tickets/{id}` clears `isOverdue`.
- The next escalation cycle re-evaluates the ticket from the manually selected priority.

Covered audit behavior:
- Automatic escalation creates an audit log with:
  - `action = AUTO_ESCALATE`
  - `entityType = TICKET`
  - `actor = SYSTEM`

Latest result:
`TicketEscalationServiceTest` passed successfully with `Tests run: 7, Failures: 0, Errors: 0`.