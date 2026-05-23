# AI Work Log

This document describes how AI assistance was used during the development of the IssueFlow backend assignment.

The main AI model used during this project was:

```text
GPT-5.5 Thinking
```

AI was used for planning, understanding requirements, designing implementation steps, debugging errors, writing and improving tests, and preparing documentation.

I reviewed the AI suggestions, adapted them to the project, ran the code locally, and verified the behavior with automated tests. I am responsible for the final submitted code, documentation, and design decisions.

---

# Initial AI Interaction Summary

## Original Prompt

I am working on the IssueFlow assignment: a RESTful backend platform - for more information please read the readme file.

I want you to help me understand how to start the project correctly and propose a clean project structure.

1. Explain the recommended high-level architecture for this project.
2. Suggest a clean package/folder structure.
3. Explain the responsibility of each package.
4. Suggest the main entities I should create.
5. Suggest the main DTOs I will probably need.
6. Suggest the service classes and what business logic should be inside each one.
7. Suggest the controller classes and what endpoints each controller should handle.
8. Suggest which features I should implement first and which features should come later.
9. Suggest what tests I should write for the first development phase.
10. Suggest what I should document in prompts.md, AI_INSTRUCTIONS.md, IMPLEMENTATION_PLAN.md, and AI_WORK_LOG.md.

Important instructions:
- Do not write full implementation code yet.
- Do not generate the whole project.
- Focus on explanation, project structure, and step-by-step guidance.
- Keep the solution simple and suitable for a junior developer assignment.
- Prefer readable, maintainable code over overly complex architecture.
- Make sure business logic is placed in services, not in controllers.
- Use DTOs for API requests and responses.
- Mention where validation, error handling, and security should be implemented.
- Point out common mistakes I should avoid.

At the end, give me a clear first task to implement, including:
- Which files/classes to create first.
- What each file should contain at a high level.
- How I can verify that this first step works.

## Summary of the AI Response

The AI suggested using a layered Spring Boot architecture:

- `Controller` layer for HTTP request handling.
- `Service` layer for business logic.
- `Repository` layer for database access.
- `Entity` layer for JPA database objects.
- `DTO` layer for request and response models.
- `Security` layer for authentication and authorization.
- `Exception` or error-handling layer for validation and response errors.

Suggested packages under `com.att.tdp.issueflow`:

- `controller`
- `services`
- `repository`
- `model.entity`
- `model.dto`
- `model.enums`
- `security`
- `config`

Main suggested entities:

- `User`
- `Project`
- `Ticket`
- `Comment`
- `Attachment`
- `AuditLog`
- `TicketDependency`

Main suggested services:

- `UserService`
- `ProjectService`
- `TicketService`
- `CommentService`
- `AttachmentService`
- `AuditLogService`
- `AuthService`

The recommended implementation order was:

1. Core setup and build verification.
2. User, project, and ticket APIs.
3. Validation and error handling.
4. Authentication and JWT protection.
5. Comments.
6. Audit logs.
7. Extended features such as dependencies, attachments, import/export, soft delete, mentions, auto escalation, and auto assignment.
8. Tests and documentation.

The first implementation task was to create the initial user/project/ticket domain and API skeleton.

---

# Authentication APIs - JWT Login, Current User, and Logout

**Date:** 2026-05-22  
**Tool:** ChatGPT  
**Model:** GPT-5.5 Thinking  

## Goal

Implement and manually verify the authentication APIs.

## How AI Helped

AI helped configure and debug the JWT authentication flow, including:

- `POST /auth/login`
- `GET /auth/me`
- `POST /auth/logout`
- Returning a signed JWT access token.
- Passing the token in the `Authorization` header.
- Testing the APIs with curl and Postman.

## What I Implemented and Reviewed Manually

I reviewed the Spring Security configuration, verified that `/auth/login` is publicly accessible, created a test user, logged in with username and password, and checked that the returned token can access protected endpoints.

## Manual Verification Performed

Example login request:

```bash
curl -i -X POST http://localhost:8080/auth/login \
  -H "Content-Type: application/json" \
  -d '{"username":"jdoe","password":"secret"}'
```

Example authenticated request:

```bash
curl -i -X GET http://localhost:8080/auth/me \
  -H "Authorization: Bearer <access-token>"
```

---

# Authentication Automated Tests

**Tool:** ChatGPT  
**Model:** GPT-5.5 Thinking  

## Goal

Convert manual authentication checks into automated Spring Boot tests.

## How AI Helped

AI suggested using `MockMvc` with `@SpringBootTest` and an H2 test database to verify login, current user retrieval, and logout behavior.

## Tests Added

- Login returns a JWT access token.
- `/auth/me` returns the current user when a valid token is provided.
- Logout invalidates the token.
- The same token returns `401 Unauthorized` after logout.

## Result

Authentication behavior was verified with automated tests.

---

# User Management Automated Tests and Debugging

**Date:** 2026-05-22  
**Tool:** ChatGPT  
**Model:** GPT-5.5 Thinking  

## Goal

Add automated integration tests for the User Management APIs and use the test failures to improve the implementation.

## How AI Helped

I used ChatGPT to design a `UserControllerTest` class using Spring Boot `MockMvc`.  
The AI helped identify which behaviors should be tested, including both successful API flows and negative/security cases.

## Tests Added

- Create a user successfully.
- Fetch all users.
- Fetch a user by id.
- Update user full name and role.
- Delete a user.
- Return `404 Not Found` for non-existing users.
- Reject invalid roles.
- Reject missing required fields such as username and email.
- Reject duplicate username and duplicate email.
- Verify that user responses do not expose password fields.
- Verify protected endpoints require authentication.

## Debugging Performed with AI Assistance

The initial test run exposed several implementation issues:

- User responses exposed encrypted passwords.
- Duplicate usernames/emails were accepted.
- Missing username/email caused database constraint exceptions instead of clean `400 Bad Request` responses.
- `PATCH /users/{id}` returned `405 Method Not Allowed`.
- `GET /users` without a token returned `200 OK` instead of being protected.
- `@NotBlank` was incorrectly used on an enum field (`Role`), causing a validation error.

## Changes Made After Debugging

- Updated user APIs to return `UserDTO` instead of the `User` entity.
- Added `CreateUserDTO` and `UpdateUserDTO`.
- Added validation for required fields.
- Added duplicate username/email checks.
- Added `PATCH /users/{id}` support.
- Replaced `@NotBlank` with `@NotNull` for enum fields.
- Updated security configuration so protected user endpoints require JWT authentication.

## Result

The User Management tests now document and verify the expected behavior of the user APIs, including security, validation, and response-shape requirements.

---

# Project Management Implementation and Tests

**Tool:** ChatGPT  
**Model:** GPT-5.5 Thinking  

## Goal

Implement and verify project management APIs.

## How AI Helped

AI helped design the project entity, DTOs, service, controller, and validation behavior.

## Implemented Behavior

- Create a project with name, description, and owner id.
- Fetch all active projects.
- Fetch a project by id.
- Update project name and description.
- Soft-delete a project.
- Hide deleted projects from standard API responses.
- Validate that project owner exists.
- Record audit logs for project state-changing actions.

## Testing Help

ChatGPT helped identify tests for:

- Creating projects.
- Fetching projects.
- Updating projects.
- Deleting projects.
- Handling missing owners.
- Hiding soft-deleted projects.
- Ensuring endpoints require JWT authentication.

---

# Ticket Management Implementation and Tests

**Tool:** ChatGPT  
**Model:** GPT-5.5 Thinking  

## Goal

Implement and verify the main ticket management requirements.

## How AI Helped

AI helped design ticket DTOs, service rules, controller endpoints, and tests for successful and invalid flows.

## Implemented Behavior

- Create a ticket with title, description, status, priority, type, project id, optional assignee id, and optional due date.
- Fetch a ticket by id.
- Fetch all active tickets for a project.
- Update ticket fields.
- Soft-delete a ticket.
- Validate ticket enum values.
- Prevent updating a ticket after it is `DONE`.
- Prevent moving ticket status backwards.
- Support optimistic locking with JPA `@Version`.
- Record audit logs for ticket changes.

## Business Rules Implemented

- Status lifecycle:
  - `TODO -> IN_PROGRESS -> IN_REVIEW -> DONE`
- Backward status transitions are rejected.
- `DONE` tickets cannot be updated.
- Manual priority updates clear `isOverdue`.
- Standard GET APIs hide soft-deleted tickets.

## Testing Help

ChatGPT helped design tests for:

- Successful ticket creation and retrieval.
- Optional assignee behavior.
- Invalid enum values.
- Missing required fields.
- Status transition validation.
- Preventing updates after `DONE`.
- Optimistic locking / concurrent update behavior.
- Soft delete behavior.
- JWT protection.
- Response shape.

---

# Comment Management Implementation and Tests

**Tool:** ChatGPT  
**Model:** GPT-5.5 Thinking  

## Goal

Implement the Comment Management feature and add automated tests for it.

## How AI Helped

I used ChatGPT to plan and implement the comment feature according to the assignment API requirements.

The feature included:

- Adding a comment to a ticket.
- Fetching all comments for a ticket.
- Updating comment content.
- Deleting a comment.
- Detecting mentioned users from comment content, such as `@jdoe`.
- Supporting optimistic locking so two users cannot edit the same comment at the same time.

## Files and Components Created or Updated

- `Comment`
- `CreateCommentDTO`
- `UpdateCommentDTO`
- `CommentDTO`
- `MentionedUserDTO`
- `CommentRepository`
- `CommentService`
- `CommentController`
- `CommentControllerTest`

## Testing Help

ChatGPT helped design tests that cover:

- Successful comment creation.
- Fetching comments for a ticket.
- Updating comments.
- Deleting comments.
- Validation errors.
- JWT protection.
- Mention parsing.
- Soft delete behavior.
- Response safety.
- Concurrent editing using JPA optimistic locking.

## Result

`CommentControllerTest` passed successfully with:

```text
Tests run: 10, Failures: 0, Errors: 0
```

---

# Audit Log Implementation and Tests

**Tool:** ChatGPT  
**Model:** GPT-5.5 Thinking  

## Goal

Implement an append-only audit log system that records state-changing actions in the application.

## How AI Helped

I used ChatGPT to design the audit log architecture and connect it to the existing services.

## Implementation Included

- Creating an `AuditLog` entity.
- Creating audit-related enums:
  - `AuditAction`
  - `AuditEntityType`
  - `AuditActor`
- Creating `AuditLogDTO`.
- Creating `AuditLogRepository`.
- Creating `AuditLogService`.
- Creating `AuditLogController`.
- Creating `CurrentUserService` to identify the current authenticated user from the JWT security context.
- Adding audit logging to state-changing service methods.

## Actions Logged

- User create, update, delete.
- Project create, update, delete, restore.
- Ticket create, update, delete, restore, import.
- Comment create, update, delete.
- Logout.
- Ticket dependency create and delete.
- Attachment create and delete.
- Auto escalation.
- Auto assignment.

## Debugging Performed with AI Assistance

During development, one audit test failed because logout did not correctly store the `performedBy` user id.  
ChatGPT helped fix this by extracting the username directly from the JWT during logout and resolving it to the user id before writing the audit log.

## Testing Help

ChatGPT helped create `AuditLogControllerTest`, which verifies:

- Audit logs are created for state-changing actions.
- Audit logs can be retrieved.
- Audit logs can be filtered by `entityType`, `entityId`, `action`, and `actor`.
- Audit log endpoints require JWT authentication.
- Logout creates an audit log.

## Result

The audit log tests passed after fixing the logout audit behavior.

---

# Ticket Dependencies Implementation and Tests

**Tool:** ChatGPT  
**Model:** GPT-5.5 Thinking  

## Goal

Implement ticket dependencies, where one ticket can be blocked by another ticket.

## How AI Helped

I used ChatGPT to design the dependency model and connect it to the existing Ticket Management logic.

## Implementation Included

- Creating a `TicketDependency` entity.
- Creating `CreateTicketDependencyDTO`.
- Creating `TicketDependencyDTO`.
- Creating `TicketDependencyRepository`.
- Creating `TicketDependencyService`.
- Creating `TicketDependencyController`.
- Updating `TicketService` so a ticket cannot transition to `DONE` while it has unresolved blockers.
- Adding audit logs for adding and removing ticket dependencies.

## Business Rules Implemented

- Both tickets must exist.
- Both tickets must belong to the same project.
- A ticket cannot depend on itself.
- The same dependency cannot be added twice.
- A ticket cannot transition to `DONE` if one or more blocker tickets are not `DONE`.
- A ticket can transition to `DONE` when all blockers are resolved.
- Removing a dependency allows the ticket to transition to `DONE`.

## Testing Help

ChatGPT helped create `TicketDependencyControllerTest`, which verifies:

- Adding dependencies.
- Listing dependencies.
- Removing dependencies.
- Missing or invalid `blockedBy`.
- Non-existing tickets.
- Tickets from different projects.
- Self-dependency.
- Duplicate dependency.
- JWT protection.
- Blocked ticket transition rules.
- Audit logs for dependency creation and deletion.

## Result

`TicketDependencyControllerTest` passed successfully with:

```text
Tests run: 13, Failures: 0, Errors: 0
```

---

# Attachment Management Implementation and Tests

**Tool:** ChatGPT  
**Model:** GPT-5.5 Thinking  

## Goal

Implement Attachment Management for tickets according to the assignment requirements.

## How AI Helped

I used ChatGPT to design and implement the attachment feature based on the required API:

- `POST /tickets/{ticketId}/attachments`
- `DELETE /tickets/{ticketId}/attachments/{attachmentId}`

## Implementation Included

- Creating an `Attachment` entity.
- Creating `AttachmentDTO`.
- Creating `AttachmentRepository`.
- Creating `AttachmentService`.
- Creating `AttachmentController`.
- Validating maximum file size of 10 MB.
- Allowing only the required content types:
  - `image/png`
  - `image/jpeg`
  - `application/pdf`
  - `text/plain`
- Rejecting unsupported file types.
- Storing attachment metadata in the database.
- Storing uploaded files in a local `uploads/attachments` directory.
- Soft-deleting attachments.
- Adding audit logs for upload and delete actions.

## Testing Help

ChatGPT helped create `AttachmentControllerTest`, which verifies:

- Successful upload.
- Allowed file types.
- Rejection of unsupported file types.
- Rejection of files larger than 10 MB.
- Missing file handling.
- Upload to non-existing ticket.
- Deleting attachments.
- Deleting non-existing attachments.
- JWT protection.
- Audit logs for upload and delete.
- Response safety, ensuring internal fields such as `storagePath`, `fileSize`, `deleted`, and `createdAt` are not exposed.

## Result

`AttachmentControllerTest` passed successfully with:

```text
Tests run: 11, Failures: 0, Errors: 0
```

---

# Ticket CSV Export and Import Tests

**Tool:** ChatGPT  
**Model:** GPT-5.5 Thinking  

## Goal

Verify the Ticket Export and Import feature according to the assignment requirements.

## How AI Helped

I used ChatGPT to design and implement automated tests for the CSV export/import flow.

## Tests Verify

- Exporting tickets for a project to CSV.
- Importing tickets from a multipart CSV file.
- Returning the import summary with `created`, `failed`, and `errors`.
- Correct handling of commas and quotes inside CSV field values.
- Validation for invalid projects and missing files.
- JWT protection for export/import endpoints.
- Audit logs for imported tickets.

## Debugging Performed with AI Assistance

While writing the tests, Java text blocks caused syntax errors because the CSV content included escaped quotes.  
ChatGPT helped fix this by replacing problematic text blocks with `String.join(...)`, making the CSV strings valid Java strings while still testing commas and quotes correctly.

## Result

`TicketCsvImportExportTest` passed successfully with:

```text
Tests run: 8, Failures: 0, Errors: 0
```

---

# Soft Delete and Restore Implementation and Tests

**Tool:** ChatGPT  
**Model:** GPT-5.5 Thinking  

## Goal

Implement and verify soft-delete recovery endpoints for tickets and projects.

## How AI Helped

I used ChatGPT to understand the requirement and add the missing restore and deleted-record listing behavior.

## Implementation Included

- Adding repository methods for finding deleted projects and tickets.
- Adding service methods for:
  - listing deleted projects
  - restoring projects
  - listing deleted tickets by project
  - restoring tickets
- Adding ADMIN-only endpoints:
  - `GET /projects/deleted`
  - `POST /projects/{id}/restore`
  - `GET /tickets/deleted?projectId=...`
  - `POST /tickets/{id}/restore`
- Enabling method-level security with `@EnableMethodSecurity`.
- Protecting restore/deleted endpoints using `@PreAuthorize("hasRole('ADMIN')")`.
- Adding `RESTORE` to the audit actions.
- Recording audit logs when a project or ticket is restored.

## Testing Help

ChatGPT helped create `SoftDeleteRestoreControllerTest`, which verifies:

- Standard APIs hide soft-deleted projects and tickets.
- ADMIN users can list deleted records.
- ADMIN users can restore deleted records.
- DEVELOPER users receive `403 Forbidden`.
- Requests without JWT receive `401 Unauthorized`.
- Restoring non-existing records returns `404 Not Found`.
- Restoring a ticket while its project is still deleted returns `400 Bad Request`.
- Restore actions are recorded in the audit log.

## Result

`SoftDeleteRestoreControllerTest` passed successfully with:

```text
Tests run: 9, Failures: 0, Errors: 0
```

---

# Persistent Mention Mechanism Implementation and Tests

**Tool:** ChatGPT  
**Model:** GPT-5.5 Thinking  

## Goal

Implement the advanced `@mention` mechanism in comments according to the assignment requirements.

## How AI Helped

I used ChatGPT to extend the original comment mention behavior from simple mention parsing into a persisted mention association.

## Implementation Included

- Creating a `CommentMention` entity to persist the association between comments and mentioned users.
- Creating `CommentMentionRepository`.
- Creating `CommentMentionService`.
- Adding `MentionsResponseDTO`.
- Adding `findByUsernameIgnoreCase` to `UserRepository`.
- Updating `CommentService` so mentions are synchronized when a comment is created or updated.
- Updating comment deletion so mention associations are removed when a comment is deleted.
- Adding `GET /users/{userId}/mentions`.
- Supporting pagination through `page` and `pageSize`.
- Returning comments where the user was mentioned, newest first.
- Including `mentionedUsers` metadata in comment responses.
- Making username matching case-insensitive, so `@JDOE` can match user `jdoe`.

## Testing Help

ChatGPT helped plan tests for:

- Creating comments with mentions.
- Returning `mentionedUsers` in comment responses.
- Retrieving all comments where a specific user was mentioned.
- Case-insensitive username matching.
- Re-evaluating mentions on comment update.
- Removing old mentions when they are deleted from comment content.
- Ensuring deleted comments do not appear in mention results.
- Pagination using `page` and `pageSize`.

## Important Implementation Note

Mentions are persisted separately from the comment content, so the application can retrieve all mentions for a user without reparsing every comment each time.

---

# Ticket Auto-Escalation Implementation and Tests

**Tool:** ChatGPT  
**Model:** GPT-5.5 Thinking  

## Goal

Implement automatic ticket priority escalation for overdue tickets.

## How AI Helped

I used ChatGPT to design and implement the auto-escalation mechanism according to the assignment requirements.

## Implementation Included

- Creating `TicketEscalationService`.
- Adding a scheduled escalation method using `@Scheduled`.
- Adding repository support for finding unresolved overdue tickets.
- Promoting overdue ticket priorities:
  - `LOW -> MEDIUM`
  - `MEDIUM -> HIGH`
  - `HIGH -> CRITICAL`
- Setting `isOverdue = true` when a ticket reaches `CRITICAL`.
- Keeping escalation idempotent for `CRITICAL` tickets.
- Ensuring escalation does not change the ticket status.
- Adding `AUTO_ESCALATE` audit logs with `actor = SYSTEM`.
- Configuring test scheduling values in `application-test.yaml` so the scheduler does not interfere with automated tests.

## Testing Help

ChatGPT helped create `TicketEscalationServiceTest`, which verifies:

- Priority escalation for overdue tickets.
- Idempotent behavior for `CRITICAL` tickets.
- No escalation for tickets without `dueDate`, future due dates, `DONE` tickets, or deleted tickets.
- Manual priority updates reset `isOverdue`.
- Escalation creates system audit logs.

## Result

`TicketEscalationServiceTest` passed successfully with:

```text
Tests run: 7, Failures: 0, Errors: 0
```

---

# Auto Assignment by Workload Implementation and Tests

**Tool:** ChatGPT  
**Model:** GPT-5.5 Thinking  

## Goal

Implement automatic ticket assignment when a ticket is created without an explicit `assigneeId`.

## How AI Helped

I used ChatGPT to understand the auto-assignment requirement and design a solution that fits the existing project structure.

## Implementation Included

- Creating `AutoAssignmentService`.
- Creating `ProjectWorkloadDTO`.
- Adding repository logic to find DEVELOPER users linked to a project.
- Adding `createdAt` to `User` so ties can be broken by registration order.
- Updating `TicketService.createTicket` so auto-assignment runs only when `assigneeId` is missing.
- Adding `GET /projects/{projectId}/workload`.
- Adding `AUTO_ASSIGN` to audit actions.
- Recording auto-assignment audit logs with `actor = SYSTEM`.

## Business Rules Implemented

- Only users with role `DEVELOPER` are candidates for auto-assignment.
- `ADMIN` users are excluded.
- Workload is calculated as the number of non-`DONE` tickets assigned to the user in the same project.
- The developer with the lowest open ticket count is selected.
- Ties are broken by registration order, using the oldest user first.
- If no linked DEVELOPER exists, the ticket is created with `assigneeId = null`.
- Explicit `assigneeId` in the create request overrides auto-assignment.
- `PATCH /tickets/{id}` can override assignment later.
- Auto-assignment is not triggered on ticket update.

## Implementation Assumption

Because the assignment did not define a separate Project Member API, the implementation treats users as linked to a project if they are either:

- the project owner, if they are a DEVELOPER, or
- already assigned to at least one ticket in that project.

This assumption affects how candidate users are selected for auto-assignment and workload reporting.

## Testing Help

ChatGPT helped create `AutoAssignmentControllerTest`, which verifies:

- Creating a ticket without `assigneeId` triggers auto-assignment.
- The least-loaded DEVELOPER is selected.
- ADMIN users are not selected.
- Ties are resolved by oldest registration time.
- A ticket remains unassigned when no linked DEVELOPER exists.
- Explicit `assigneeId` prevents auto-assignment.
- PATCH assignment override works.
- Auto-assignment does not run again on update.
- `GET /projects/{projectId}/workload` returns open ticket counts.
- Workload results are sorted by `openTicketCount` ascending.
- `AUTO_ASSIGN` audit logs are created with `actor = SYSTEM`.

## Result

`AutoAssignmentControllerTest` passed successfully with:

```text
Tests run: 10, Failures: 0, Errors: 0
```

---

# Test Database Cleanup and Regression Debugging

**Tool:** ChatGPT  
**Model:** GPT-5.5 Thinking  

## Goal

Fix full-suite test failures caused by database foreign-key relationships after adding new features.

## How AI Helped

After adding attachments, comment mentions, ticket dependencies, audit logs, and other related entities, some older tests failed because their setup methods deleted database records in the wrong order.

## Failures Investigated

- Foreign-key errors when deleting users while projects still referenced them.
- Foreign-key errors when deleting tickets while attachments or dependencies still referenced them.
- Old tests expecting behavior that changed after new requirements were implemented.

## Changes Made After Debugging

- Added a shared `TestDatabaseCleaner`.
- Used `JdbcTemplate` to disable referential integrity during test cleanup.
- Deleted all test data from dependent tables before parent tables.
- Replaced repeated `repository.deleteAll()` setup logic with `databaseCleaner.clean()`.
- Updated old tests affected by the new auto-assignment behavior.
- Updated security expectations after protected endpoints were closed behind JWT authentication.

## Why This Matters

This made the automated test suite more stable and reduced duplicated cleanup logic across test classes.

---

# Documentation Review and Submission Preparation

**Tool:** ChatGPT  
**Model:** GPT-5.5 Thinking  

## Goal

Prepare documentation for submission and ensure it matches the assignment requirements and the actual implementation.

## How AI Helped

I used ChatGPT to review what should appear in:

- `README.md`
- `run.md`
- `TESTING.md`
- `AI_WORK_LOG.md`
- `prompts.md`
- `AI_INSTRUCTIONS.md`
- `IMPLEMENTATION_PLAN.md`

ChatGPT helped identify that the documentation should include:

- Project overview.
- Main technologies.
- Setup and run instructions.
- Database instructions.
- Authentication flow.
- API endpoints grouped by feature.
- How to run tests.
- Test coverage by feature.
- AI usage summary.
- Prompt history.
- Implementation assumptions.
- Known limitations or design decisions.

## Important Documentation Decisions

- The assignment PDF was treated as local context only and should not be committed to a public repository.
- AI usage was documented transparently.
- The model name used for assistance was stated explicitly.
- The documentation includes that I reviewed, tested, and remain responsible for the submitted code.

---

# Final Verification Before Submission

Before submission, I should run:

```bash
./mvnw clean test
```

I should also verify:

```bash
git status
```

Local-only files such as the assignment PDF under `local-context/` should not be committed.

---

# Final Responsibility Statement

I used AI assistance during planning, implementation, debugging, testing, and documentation.

The main model used was:

```text
GPT-5.5 Thinking
```

I reviewed the generated suggestions, adapted them to the project, ran the implementation locally, and verified the behavior with automated tests.

I understand that I am responsible for the final submitted code, documentation, and design decisions.