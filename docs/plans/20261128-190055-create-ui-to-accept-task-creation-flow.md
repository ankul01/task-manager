---
plan_id: 20261128-190055-create-ui-to-accept-task-creation-flow
status: draft
created_at: 2026-11-28T19:00:55Z
model: gemini-4-hydrogen
route_name: gemini-hydrogen
workflow_run_url: https://github.com/ankul01/task-manager/actions/runs/46178888649
requirement: "I want to create and manage tasks from UI. so come up with plan for this requirements."
---

# Draft Plan: 20261128-190055-create-ui-to-accept-task-creation-flow

> **Human Review Required:** Merging this Pull Request to the default branch marks this exact file and commit SHA as approved for implementation.

## 1. Clarifying Questions and Assumptions
### Clarifying Questions
- None

### Assumptions
- **Service Stack & Packaging:** The target codebase is (or will follow) a Java 21 + Spring Boot 3 Maven service deployed as a single container on Render Free (512 MB RAM) via `ghcr.io`. No repository files were provided in the prompt, so package names and existing configuration files must be matched against the actual repository at implementation time.
- **UI Delivery Model:** To avoid introducing a separate Node.js build pipeline or second Render service within a single-PR scope, the task management UI will be delivered as static web assets (`index.html`, `styles.css`, `app.js`) under `src/main/resources/static/` and served directly by Spring Boot at `/`.
- **Persistence:** Tasks are persisted via Spring Data JPA (`TaskEntity` + `TaskRepository`) against the configured `DataSource` (PostgreSQL in production via environment-injected credentials, with H2 or Testcontainers/H2 for automated tests and local fallback).
- **Authorization & Workspace Model:** This specification assumes a single-workspace task list without introducing a new authentication system. If Spring Security already exists in the repository, existing authentication/CSRF rules must remain intact and apply to `/api/tasks/**` and static UI routes.
- **Task Schema:** A task consists of `id` (UUID), `title` (required, max 120 chars), `description` (optional, max 1000 chars), `status` (`TODO`, `IN_PROGRESS`, `DONE`), `priority` (`LOW`, `MEDIUM`, `HIGH`), `dueDate` (optional ISO-8601 `YYYY-MM-DD`), `createdAt`, and `updatedAt`.

## 2. Scope and Non-Goals
- **In Scope:**
  - Backend domain model, JPA entity, repository, transactional service, and REST controller for task CRUD and status updates under `/api/tasks`.
  - Immutable Java `record` DTOs with Jakarta Bean Validation and centralized RFC 7807 `ProblemDetail` error handling via `@RestControllerAdvice`.
  - Responsive browser UI under `src/main/resources/static/` supporting task creation, viewing, filtering/searching, editing, quick status transitions, and deletion, with explicit loading, empty, and error states.
  - Zero-DB fast health endpoint (`GET /api/ping` or existing `/actuator/health` check) and Render Free server configuration (`server.forward-headers-strategy=framework`, `${PORT:8080}`).
  - Unit tests (`@WebMvcTest` + service unit tests) covering validation, status transitions, error responses, and persistence mapping.
- **Non-Goals:**
  - User registration, login, OAuth/JWT flows, or multi-tenant access control.
  - Real-time multi-client synchronization (WebSockets/SSE), recurring tasks, file attachments, comments, or email/push notifications.
  - Introducing a separate SPA framework build toolchain (e.g., Vite/React/Next.js) or modifying CI/CD workflows.

## 3. Acceptance Criteria
1. **Create Task (API & UI):**
   - Given a valid payload `{ "title": "Prepare release", "description": "Tag v1.0", "priority": "HIGH", "dueDate": "2026-05-01" }`, `POST /api/tasks` returns `201 Created` with a `Location` header and a `TaskResponse` JSON body having server-generated `id`, default `status: "TODO"`, `createdAt`, and `updatedAt`.
   - From the UI, submitting the create form adds the new task to the visible list without a full page reload and resets the form.
2. **Validation & Error Contract:**
   - Given a `POST /api/tasks` or `PUT /api/tasks/{id}` request with a blank `title`, `title` > 120 chars, `description` > 1000 chars, or invalid enum/date format, the API returns `400 Bad Request` with `Content-Type: application/problem+json` (RFC 7807 `ProblemDetail`) containing field-level validation details and no stack traces.
   - The UI displays inline validation or banner errors returned by the API without losing unsaved form inputs.
3. **List, Filter, and Search Tasks:**
   - `GET /api/tasks` supports optional `status`, `priority`, and `q` (case-insensitive substring match against `title` and `description`) query parameters and returns `200 OK` with matching `TaskResponse` items ordered deterministically (e.g., `createdAt` descending).
   - Changing status/priority filters or typing in the UI search box updates the rendered task list and displays a distinct empty state when zero tasks exist vs. when zero tasks match active filters.
4. **Update & Quick Status Transition:**
   - `PUT /api/tasks/{id}` updates mutable fields (`title`, `description`, `status`, `priority`, `dueDate`) and returns `200 OK` with updated `updatedAt`.
   - `PATCH /api/tasks/{id}/status` with `{ "status": "DONE" }` transitions the task status and returns `200 OK`.
   - Changing a task's status control or saving edits in the UI persists across a browser refresh.
5. **Delete & Not Found Handling:**
   - `DELETE /api/tasks/{id}` removes the task and returns `204 No Content`.
   - `GET`, `PUT`, `PATCH`, or `DELETE` on a non-existent UUID returns `404 Not Found` with RFC 7807 `ProblemDetail`.
   - Deleting a task from the UI requires confirmation before issuing `DELETE /api/tasks/{id}` and removes the item from the list on success.
6. **Health & Security Hygiene:**
   - `GET /api/ping` (or configured health path) responds with `200 OK` in `< 50ms` without querying the database.
   - User-supplied `title` and `description` strings are rendered safely in the DOM (no script execution on `<script>` or HTML payloads).
   - `mvn -B test` passes cleanly with zero test failures.

## 4. Proposed Implementation Steps

### Protected Paths & Operational Guardrails
- **Do not modify:** `.github/workflows/**` (CI/CD pipelines), existing authentication/security filters (unless strictly registering public/authenticated route matchers per existing policy), or existing production database migrations (only add new additive migrations if Flyway/Liquibase is already configured).
- **Secrets:** Never hardcode database credentials or secrets; reference environment variables only in configuration.

### Step 1: Verify Dependencies and Runtime Configuration
- Target files: `pom.xml` (only if `spring-boot-starter-web`, `spring-boot-starter-data-jpa`, `spring-boot-starter-validation`, or test dependencies are missing), `src/main/resources/application.properties` (or `application.yml`).
- Ensure `server.port=${PORT:8080}` and `server.forward-headers-strategy=framework` are set.
- If OpenAPI/Swagger (`springdoc`) is present, ensure `/actuator/**` is excluded from public specs.
- If Flyway/Liquibase is already active in the repo, add a new versioned additive migration (e.g., `V<next>__create_tasks_table.sql`) under `src/main/resources/db/migration/`; otherwise rely on configured JPA schema properties and ensure an index exists on `status` and `created_at`.

### Step 2: Implement Task Domain & Persistence Layer
- Target package: `<base-package>.task.domain` and `<base-package>.task.repository`.
- Create enums `TaskStatus` (`TODO`, `IN_PROGRESS`, `DONE`) and `TaskPriority` (`LOW`, `MEDIUM`, `HIGH`).
- Create JPA `@Entity` `TaskEntity` mapped to table `tasks` with fields: `id` (`UUID`, primary key), `title` (`VARCHAR(120)`, non-null), `description` (`VARCHAR(1000)`, nullable), `status` (`EnumType.STRING`, non-null), `priority` (`EnumType.STRING`, non-null), `dueDate` (`LocalDate`, nullable), `createdAt` (`Instant`, non-null, updatable=false), `updatedAt` (`Instant`, non-null). Use `@PrePersist` / `@PreUpdate` (or JPA auditing) to maintain `createdAt` and `updatedAt`.
- Create `TaskRepository extends JpaRepository<TaskEntity, UUID>` with query/specification support for optional `status`, `priority`, and case-insensitive `q` filtering ordered by `createdAt` descending.
- **Invariant:** `TaskEntity` must never appear in controller signatures or responses.

### Step 3: Implement Immutable DTOs, Service Layer, and Exception Handling
- Target packages: `<base-package>.task.dto`, `<base-package>.task.service`, `<base-package>.task.exception`.
- Define immutable Java `record` DTOs:
  - `CreateTaskRequest(@NotBlank @Size(max = 120) String title, @Size(max = 1000) String description, TaskPriority priority, LocalDate dueDate)`
  - `UpdateTaskRequest(@NotBlank @Size(max = 120) String title, @Size(max = 1000) String description, @NotNull TaskStatus status, @NotNull TaskPriority priority, LocalDate dueDate)`
  - `UpdateTaskStatusRequest(@NotNull TaskStatus status)`
  - `TaskResponse(UUID id, String title, String description, TaskStatus status, TaskPriority priority, LocalDate dueDate, Instant createdAt, Instant updatedAt)`
- Implement `TaskService` using **constructor injection only**:
  - Annotate `listTasks(...)` and `getTask(UUID id)` with `@Transactional(readOnly = true)`.
  - Annotate `createTask`, `updateTask`, `updateTaskStatus`, and `deleteTask` with `@Transactional`.
  - Normalize/trim `title` and `description`; default `status = TODO` and `priority = MEDIUM` when omitted on creation; throw `TaskNotFoundException` when `id` is absent.
  - Map explicitly between `TaskEntity` and `TaskResponse`.
- Add or extend `@RestControllerAdvice` (`GlobalExceptionHandler`) returning RFC 7807 `ProblemDetail`:
  - `TaskNotFoundException` -> `404 Not Found`
  - `MethodArgumentNotValidException` -> `400 Bad Request` with structured field error map in `ProblemDetail` properties
  - `HttpMessageNotReadableException` & `MethodArgumentTypeMismatchException` -> `400 Bad Request`
  - Fallback `Exception` -> `500 Internal Server Error` with generic detail message (no stack trace or internal class names).

### Step 4: Implement REST Controllers & Health Endpoint
- Target package: `<base-package>.task.controller` (and `<base-package>.health` if no fast zero-DB health endpoint exists).
- Implement `TaskController` at `/api/tasks` using constructor injection:
  - `GET /api/tasks` (`status`, `priority`, `q` optional params) -> `200 OK`
  - `GET /api/tasks/{id}` -> `200 OK`
  - `POST /api/tasks` (`@Valid @RequestBody CreateTaskRequest`) -> `201 Created` with `Location` URI
  - `PUT /api/tasks/{id}` (`@Valid @RequestBody UpdateTaskRequest`) -> `200 OK`
  - `PATCH /api/tasks/{id}/status` (`@Valid @RequestBody UpdateTaskStatusRequest`) -> `200 OK`
  - `DELETE /api/tasks/{id}` -> `204 No Content`
- If no fast zero-DB health endpoint exists, add `GET /api/ping` returning `200 OK` (`Map.of("status", "ok")`) without touching `TaskRepository`.

### Step 5: Build Responsive Task Management UI
- Target directory: `src/main/resources/static/` (`index.html`, `styles.css`, `app.js`).
- Implement a responsive layout (mobile-first single column expanding to desktop grid/controls):
  - **Header & Summary Bar:** App title and live counts by status (`TODO`, `IN_PROGRESS`, `DONE`).
  - **Create / Edit Task Panel:** Accessible form supporting both creating a new task and editing an existing task, with client-side constraints matching backend rules (`maxlength="120"` / `"1000"`) plus server `ProblemDetail` error rendering.
  - **Filter & Search Bar:** Status selector, priority selector, and debounced search input triggering `GET /api/tasks`.
  - **Task List:** Cards/rows displaying title, description, priority badge, formatted due date (with visual overdue indicator when `dueDate < today` and `status !== 'DONE'`), inline status selector (`PATCH /api/tasks/{id}/status`), Edit button, and Delete button with confirmation prompt.
  - **State Handling & Security:** Explicit loading indicator, empty states, retryable error banner, disabled submit buttons during in-flight requests, and strict DOM `textContent` assignment (no raw `innerHTML` interpolation of user data).

### Step 6: Add Automated Tests & Container/Deploy Check
- Target directory: `src/test/java/`.
- Write JUnit 5 unit tests for `TaskService` (mocking `TaskRepository`) covering defaults, trimming, not-found exceptions, and entity-to-DTO mapping.
- Write `@WebMvcTest(TaskController.class)` + `MockMvc` tests covering all 6 `/api/tasks` endpoints, Bean Validation `400` `ProblemDetail` payloads, invalid UUID/enum handling, `404` responses, and `GET /api/ping` `< 50ms` zero-DB behavior.
- Verify `Dockerfile` and `render.yaml` (create only if absent and required by repo conventions) package the static assets cleanly inside the Spring Boot JAR under the 512 MB RAM JVM flags.

## 5. Verification, Risks & Rollback
- **Verification:**
  - Build & run full test suite: `mvn -B clean test`
  - Package executable JAR (verifies static assets and Spring Boot packaging): `mvn -B package`
  - Local smoke check (optional if runtime available): start with `java -Dserver.port=8080 -jar target/*.jar`, verify `GET /api/ping` returns `200`, open `http://localhost:8080/` and verify create, filter, edit, status change, and delete flows persist across page reload.
- **Risks & Mitigations:**
  - *Existing Spring Security / CSRF Blocking Static UI or Mutating Calls:* If Spring Security is already configured in the repo, `POST`/`PUT`/`PATCH`/`DELETE` from `fetch()` could fail with `401`/`403`. **Mitigation:** Inspect existing security config during implementation; integrate CSRF token headers or follow the repo's existing `/api/**` security policy without weakening existing auth rules.
  - *Ephemeral Data Loss on Render Free:* If the service uses in-memory H2 in production instead of a persistent PostgreSQL `DataSource`, tasks will reset on container restarts/redeploys. **Mitigation:** Bind `spring.datasource.*` via environment variables to a persistent database in production and fail fast or document local H2 fallback clearly.
  - *XSS via Unsanitized Task Content:* Rendering `title` or `description` with `innerHTML` would expose stored XSS. **Mitigation:** Enforce `document.createElement` + `textContent` for all dynamic task text in `app.js`.
  - *Schema Migration Conflicts:* Using `ddl-auto=update` in production or modifying existing migrations can cause startup failure. **Mitigation:** Only add a new additive Flyway/Liquibase migration if a migration tool is present; otherwise keep schema changes strictly additive.
- **Rollback:**
  - Zero-downtime rollback is achieved by reverting the pull request commit and redeploying the previous `ghcr.io` image tag on Render (`render.yaml` / Render dashboard rollback). Because the change introduces a self-contained `/api/tasks` endpoint, static UI assets, and an additive `tasks` table without altering existing endpoints or tables, rolling back the application image leaves no breaking side effects on existing features.

```json plan-manifest
{
  "tasks": [
    {
      "id": "task-api",
      "title": "Implement Task CRUD REST API, JPA persistence, and tests",
      "type": "api",
      "description": "Add TaskStatus/TaskPriority enums, TaskEntity, TaskRepository, immutable Java record DTOs with Jakarta validation, transactional TaskService, TaskController (/api/tasks and /api/ping), RFC 7807 ProblemDetail handler, and JUnit 5 / MockMvc tests.",
      "depends_on": [],
      "owned_paths": [
        "src/main/java/",
        "src/test/java/",
        "src/main/resources/application.properties",
        "src/main/resources/application.yml",
        "src/main/resources/db/",
        "pom.xml"
      ],
      "skills": ["backend-java"],
      "acceptance_criteria": [
        "GET/POST/PUT/PATCH/DELETE /api/tasks endpoints conform to DTO validation and RFC 7807 ProblemDetail error responses.",
        "TaskEntity is never exposed in controller signatures or responses.",
        "Zero-DB health check responds with HTTP 200 in under 50ms.",
        "mvn -B test passes cleanly."
      ]
    },
    {
      "id": "task-ui",
      "title": "Build responsive Task Management web UI",
      "type": "ui",
      "description": "Create index.html, styles.css, and app.js under src/main/resources/static/ implementing task creation, editing, quick status updates, deletion confirmation, search/status/priority filtering, loading/empty/error states, and XSS-safe DOM rendering.",
      "depends_on": ["task-api"],
      "owned_paths": [
        "src/main/resources/static/"
      ],
      "skills": [],
      "acceptance_criteria": [
        "UI loads cleanly at / on both mobile and desktop viewports.",
        "Users can create, filter, search, edit, transition status, and delete tasks via /api/tasks.",
        "Loading, empty, validation error, and API failure states render clearly without innerHTML XSS exposure."
      ]
    }
  ]
}
```
