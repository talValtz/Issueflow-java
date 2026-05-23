# AI Interaction Summary

## Original Prompt

I am working on the IssueFlow assignment: a RESTful backend platform- for more information please read the readme file.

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

## Summary of the AI response

### High-level architecture
- Use a layered Spring Boot architecture:
  - `Controller` layer for request handling.
  - `Service` layer for business logic.
  - `Repository` layer for database access.
  - `Entity` layer for JPA objects.
  - `DTO` layer for API models.
  - `Exception`/`Error` layer for centralized handling.

### Package structure
Suggested packages under `com.att.tdp.issueflow`:
- `controller`
- `service`
- `repository`
- `model.entity`
- `model.dto`
- `model.enum`
- `exception`
- `config`
- `security`
- optionally `mapper`

### Package responsibilities
- `controller`: endpoint mapping and DTO binding.
- `service`: business rules and orchestration.
- `repository`: JPA data access.
- `model.entity`: database entities.
- `model.dto`: request/response models.
- `model.enum`: domain enums.
- `exception`: custom exceptions and global error handling.
- `config`: application configuration.
- `security`: auth and authorization later.

### Main entities
- `User`
- `Project`
- `Ticket`
- `Comment`
- `Attachment`
- `AuditLog`
- `TicketDependency`

### Main DTOs
- User request/response DTOs
- Project request/response DTOs
- Ticket create/update/response DTOs
- Comment create/update/response DTOs
- Attachment response DTO
- CSV import result DTO
- Audit log response DTO
- Workload response DTO
- Error response DTO

### Suggested service classes
- `UserService`
- `ProjectService`
- `TicketService`
- `CommentService`
- `AttachmentService`
- `AuditLogService`
- `AuthService` (later)

### Suggested controller classes and endpoints
- `AuthController`
- `UserController`
- `ProjectController`
- `TicketController`
- `CommentController`
- `AttachmentController`
- `AuditLogController`

### Feature order
1. Core setup and build verification.
2. Entities, repositories, DTOs, services, controllers for users/projects/tickets.
3. Validation and error handling.
4. Comments and mentions.
5. Soft delete and restore.
6. Audit logging.
7. CSV import/export, attachments, auth, schedulers.

### Test plan for phase one
- Unit tests for services.
- Repository tests with H2.
- Controller tests for basic endpoints.
- Validation tests for invalid input.

### Documentation guidance
- `prompts.md`: record AI prompts and key design questions.
- `AI_INSTRUCTIONS.md`: capture instructions you gave the agent.
- `IMPLEMENTATION_PLAN.md`: document the development plan and milestones.
- `AI_WORK_LOG.md`: track the AI’s assistance and decisions.

### First implementation task
Create the initial user/project/ticket domain and API skeleton:
- Entities: `User`, `Project`, `Ticket`
- Repositories for each entity
- DTOs for `User`
- `UserService`
- `UserController`

Verify by building, running the app, and testing a simple `/users` endpoint.



## Prompt: Documentation and Submission Review

**Tool:** ChatGPT  
**Model:** GPT-5.5 Thinking  

```text
I want to prepare the IssueFlow project for submission.

Please help me review the assignment requirements, compare them against the current implementation, and identify what should be documented in README.md, run.md, TESTING.md, AI_WORK_LOG.md, prompts.md, AI_INSTRUCTIONS.md, and IMPLEMENTATION_PLAN.md.

Focus on:
- Making the documentation accurate and professional.
- Ensuring all implemented features are documented.
- Ensuring missing or partially implemented features are not falsely claimed.
- Explaining AI usage clearly.
- Including setup, build, run, and test instructions.
- Mentioning the model used.
- Adding a responsibility statement that I reviewed and tested the final code.
```

---

## Prompt: Auto Assignment by Workload

**Tool:** ChatGPT  
**Model:** GPT-5.5 Thinking  

```text
Help me implement Auto Assignment to Users by Workload for the IssueFlow assignment.

Requirements:
- When a ticket is created without assigneeId, select the least-loaded DEVELOPER in the project.
- Workload is the count of non-DONE tickets assigned to each user in the same project.
- Ties are broken by registration order.
- ADMIN users are excluded.
- If no linked DEVELOPER exists, the ticket remains unassigned.
- Add GET /projects/{projectId}/workload.
- Add AUTO_ASSIGN audit logs with actor = SYSTEM.
- Auto-assignment must not run on update.
- Explicit assigneeId must override auto-assignment.

Please guide me step by step, ask for any missing files, and help me write tests.
```

---

## Prompt: Persistent @Mention Mechanism

**Tool:** ChatGPT  
**Model:** GPT-5.5 Thinking  

```text
Help me implement the advanced @Mention mechanism in comments.

Requirements:
- When a comment contains @username, persist the mention association.
- GET /users/{userId}/mentions returns comments where that user was mentioned.
- Results should be newest first.
- Mention metadata should appear in comment responses.
- On comment update, mentions should be re-evaluated.
- Newly added mentions should be created.
- Removed mentions should be deleted.
- Username matching should be case-insensitive.

Please help me design the entity, repository, service, controller endpoint, DTOs, and tests.
```

---

## Prompt: Test Suite Debugging

**Tool:** ChatGPT  
**Model:** GPT-5.5 Thinking  

```text
My full Spring Boot test suite is failing after adding new entities and relationships.

Please help me analyze the Maven test output, identify whether failures are caused by business logic, security config, or database cleanup order, and propose a clean fix.

I want a maintainable solution that avoids repeating repository.deleteAll() in the wrong order across many test classes.
```



---

## Prompt: Repository Documentation Review with Claude 4.5 / GitHub Copilot

**Tool:** GitHub Copilot / Claude  
**Model:** Claude 4.5  
**Goal:** Review the repository documentation against the assignment requirements and suggest improvements before submission.

```text
You are working inside the current VS Code workspace for the IssueFlow Java Spring Boot project.

Important:
Do not ask me to run ls, paste files, or manually provide the project structure.
Use the current workspace context and available tools to inspect files yourself.
If you cannot access a file, state the exact file path you could not access and continue with the files you can access.

Goal:
Review the repository against the full IssueFlow assignment requirements and improve the documentation for submission.

First, inspect the repository:
- README.md
- run.md
- TESTING.md
- AI_WORK_LOG.md
- prompts.md
- src/main/java
- src/test/java
- pom.xml
- compose.yml or docker-compose.yml if present
- application.yaml and application-test.yaml if present
- local-context/IssueFlow-requirements.pdf if accessible

If the PDF cannot be read directly, use any extracted requirements text file in local-context, or ask for only that specific file conversion. Do not stop the review just because the PDF is unavailable.

Assignment areas to verify:
1. User Management
2. Authentication with JWT
3. Project Management
4. Ticket Management
5. Comment Management
6. Audit Log
7. Ticket Dependencies
8. Attachment Management
9. Ticket CSV Export and Import
10. Soft Delete and Restore
11. @Mention Mechanism in Comments
12. Auto-Scheduling Escalation
13. Auto Assignment by Workload
14. Input validation and error handling
15. Database and persistence
16. Testing
17. Documentation
18. AI and agent usage documentation

Tasks:
1. Compare the assignment requirements against the actual implementation.
2. Check controllers, services, entities, DTOs, repositories, security config, and tests.
3. Update or create documentation files needed for submission:
   - README.md
   - run.md
   - TESTING.md
   - AI_WORK_LOG.md
   - prompts.md if missing or incomplete
4. Keep documentation factual and aligned with the real code.
5. Do not invent implemented features.
6. If something is missing or partially implemented, document it clearly.
7. Do not make large code changes unless required for documentation correctness.
8. Do not include or commit the requirements PDF. It is local context only.

README.md should include:
- Project overview
- Technologies used
- Main features
- Authentication flow
- API endpoints grouped by feature
- ADMIN-only endpoints
- Important assumptions
- How the implementation satisfies the assignment

run.md should include:
- Prerequisites
- How to start the database
- How to build the project
- How to run the app
- How to run tests
- Local configuration and profiles

TESTING.md should include:
- How to run tests
- Main test classes
- What each test class verifies
- Security tests
- Business rule tests
- CSV tests
- Attachment tests
- Soft delete/restore tests
- Mention tests
- Auto escalation tests
- Auto assignment tests

AI_WORK_LOG.md / prompts.md should include:
- AI tools used
- Model used
- Main ways AI helped
- Prompt categories or example prompts
- Debugging and testing assistance
- Statement that the developer reviewed, understood, and tested the final code

Final response format:
1. Files updated
2. Summary of changes
3. Requirement coverage checklist
4. Missing or unclear items
5. Suggested fixes before submission
6. Files that should not be committed


