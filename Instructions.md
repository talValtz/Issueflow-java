# AI Instructions Used During Development

During this assignment, I used AI assistance as a development support tool.

This file summarizes the general instructions and boundaries I gave to the AI while working on the IssueFlow backend project.

## Model Used

The main model used was:

```text
GPT-5.5 Thinking
```

I also used AI assistance through development tools such as GitHub Copilot / Claude for repository and documentation review.

## AI Tools and Prompt Engineering References

During the assignment, I used AI assistance from:

- ChatGPT with GPT-5.5 Thinking
- GitHub Copilot / Claude inside the development environment for repository and documentation review

In addition, I reviewed official prompt engineering guidance for AI models in order to write clearer and more effective prompts.

This helped me structure prompts with:
- Clear goals
- Relevant project context
- Specific instructions
- Expected output format
- Constraints and boundaries
- Requests to avoid inventing features that were not implemented

For example, when asking GitHub Copilot / Claude to review the repository documentation, I used a structured prompt that asked it to inspect the workspace, compare the implementation against the assignment requirements, update documentation, and report missing or unclear items.

## General Instructions Given to the AI

The AI was instructed to:

- Explain concepts before writing code.
- Keep the architecture simple and suitable for a junior developer assignment.
- Use a layered Spring Boot structure.
- Keep business logic in services, not controllers.
- Use DTOs for request and response bodies.
- Avoid exposing entity internals such as passwords, storage paths, deleted flags, or JPA metadata.
- Ask for existing files before suggesting changes that depend on the current implementation.
- Provide full file versions when code replacement was needed.
- Include validation and error handling.
- Add automated tests for successful flows and edge cases.
- Include security tests for unauthorized and forbidden requests.
- Include business-rule tests for important assignment constraints.
- Document implementation assumptions honestly.
- Avoid claiming that a feature is complete unless it was implemented and tested.
- Prefer readable and maintainable code over overly complex architecture.
- Use the current repository/workspace context when available.
- Compare documentation against the actual implementation before suggesting changes.
- Follow prompt-engineering best practices such as clear goals, explicit context, step-by-step tasks, and expected output format.
- Use GitHub Copilot / Claude for repository-aware review and documentation checks.

## Documentation Instructions Given to the AI

The AI was also instructed to help prepare submission documentation, including:

- README.md
- run.md
- TESTING.md
- AI_WORK_LOG.md
- prompts.md
- AI_INSTRUCTIONS.md
- IMPLEMENTATION_PLAN.md

The documentation was expected to:

- Match the actual implementation.
- Avoid inventing features that were not implemented.
- Mention important assumptions and design decisions.
- Explain how to run the application and tests.
- Clearly describe how AI was used.
- State which model was used.
- Include a responsibility statement.

## Boundaries

AI suggestions were not accepted blindly.

I reviewed the generated suggestions, adapted them to the existing codebase, and tested the implementation locally.

The AI was used for guidance, planning, debugging, test design, and documentation support, but the final implementation decisions were reviewed by me.

## Developer Responsibility

AI suggestions were reviewed and adapted manually.

I ran the code and tests locally and I am responsible for the final implementation, documentation, and design decisions.