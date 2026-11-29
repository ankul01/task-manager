package com.taskmanager.controller;

import com.taskmanager.domain.TaskPriority;
import com.taskmanager.domain.TaskStatus;
import com.taskmanager.dto.CreateTaskRequest;
import com.taskmanager.dto.TaskResponse;
import com.taskmanager.dto.UpdateTaskRequest;
import com.taskmanager.dto.UpdateTaskStatusRequest;
import com.taskmanager.service.TaskService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.net.URI;
import java.util.List;
import java.util.UUID;
import org.springframework.http.MediaType;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

@Tag(name = "Tasks", description = "Create, list, update, and delete tasks")
@RestController
@RequestMapping("/api/tasks")
@Validated
public class TaskController {

  private final TaskService taskService;

  public TaskController(TaskService taskService) {
    this.taskService = taskService;
  }

  @Operation(summary = "Create a task", description = "Creates a new task and returns its representation.")
  @ApiResponses({
    @ApiResponse(
        responseCode = "201",
        description = "Task created",
        content = @Content(schema = @Schema(implementation = TaskResponse.class))),
    @ApiResponse(
        responseCode = "400",
        description = "Validation error",
        content = @Content(schema = @Schema(implementation = ProblemDetail.class))),
    @ApiResponse(
        responseCode = "500",
        description = "Unexpected error",
        content = @Content(schema = @Schema(implementation = ProblemDetail.class)))
  })
  @PostMapping
  public ResponseEntity<TaskResponse> create(@Valid @RequestBody CreateTaskRequest request) {
    TaskResponse created = taskService.create(request);
    URI location =
        ServletUriComponentsBuilder.fromCurrentRequest()
            .path("/{id}")
            .buildAndExpand(created.id())
            .toUri();
    return ResponseEntity.created(location).body(created);
  }

  @Operation(
      summary = "List tasks",
      description = "Returns tasks filtered by optional status, priority, and search query.")
  @ApiResponses({
    @ApiResponse(
        responseCode = "200",
        description = "Task list",
        content =
            @Content(
                mediaType = MediaType.APPLICATION_JSON_VALUE,
                schema = @Schema(implementation = TaskResponse.class)))
  })
  @GetMapping
  public List<TaskResponse> list(
      @Parameter(description = "Filter by status") @RequestParam(required = false) TaskStatus status,
      @Parameter(description = "Filter by priority") @RequestParam(required = false)
          TaskPriority priority,
      @Parameter(description = "Case-insensitive search in title and description")
          @RequestParam(required = false)
          String q) {
    return taskService.list(status, priority, q);
  }

  @Operation(summary = "Get task by id")
  @ApiResponses({
    @ApiResponse(
        responseCode = "200",
        description = "Task found",
        content = @Content(schema = @Schema(implementation = TaskResponse.class))),
    @ApiResponse(
        responseCode = "404",
        description = "Task not found",
        content = @Content(schema = @Schema(implementation = ProblemDetail.class)))
  })
  @GetMapping("/{id}")
  public TaskResponse getById(
      @Parameter(description = "Task identifier") @PathVariable UUID id) {
    return taskService.getById(id);
  }

  @Operation(summary = "Update a task")
  @ApiResponses({
    @ApiResponse(
        responseCode = "200",
        description = "Task updated",
        content = @Content(schema = @Schema(implementation = TaskResponse.class))),
    @ApiResponse(
        responseCode = "400",
        description = "Validation error",
        content = @Content(schema = @Schema(implementation = ProblemDetail.class))),
    @ApiResponse(
        responseCode = "404",
        description = "Task not found",
        content = @Content(schema = @Schema(implementation = ProblemDetail.class)))
  })
  @PutMapping("/{id}")
  public TaskResponse update(
      @Parameter(description = "Task identifier") @PathVariable UUID id,
      @Valid @RequestBody UpdateTaskRequest request) {
    return taskService.update(id, request);
  }

  @Operation(summary = "Update task status")
  @ApiResponses({
    @ApiResponse(
        responseCode = "200",
        description = "Status updated",
        content = @Content(schema = @Schema(implementation = TaskResponse.class))),
    @ApiResponse(
        responseCode = "400",
        description = "Validation error",
        content = @Content(schema = @Schema(implementation = ProblemDetail.class))),
    @ApiResponse(
        responseCode = "404",
        description = "Task not found",
        content = @Content(schema = @Schema(implementation = ProblemDetail.class)))
  })
  @PatchMapping("/{id}/status")
  public TaskResponse updateStatus(
      @Parameter(description = "Task identifier") @PathVariable UUID id,
      @Valid @RequestBody UpdateTaskStatusRequest request) {
    return taskService.updateStatus(id, request);
  }

  @Operation(summary = "Delete a task")
  @ApiResponses({
    @ApiResponse(responseCode = "204", description = "Task deleted"),
    @ApiResponse(
        responseCode = "404",
        description = "Task not found",
        content = @Content(schema = @Schema(implementation = ProblemDetail.class)))
  })
  @DeleteMapping("/{id}")
  public ResponseEntity<Void> delete(@Parameter(description = "Task identifier") @PathVariable UUID id) {
    taskService.delete(id);
    return ResponseEntity.noContent().build();
  }
}