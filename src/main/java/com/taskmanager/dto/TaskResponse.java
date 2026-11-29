package com.taskmanager.dto;

import com.taskmanager.domain.Task;
import com.taskmanager.domain.TaskPriority;
import com.taskmanager.domain.TaskStatus;
import io.swagger.v3.oas.annotations.media.Schema;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

@Schema(description = "Task representation returned by the API")
public record TaskResponse(
    @Schema(description = "Unique task id") UUID id,
    @Schema(description = "Task title", example = "Prepare release") String title,
    @Schema(description = "Task description", example = "Tag v1.0") String description,
    @Schema(description = "Current status", example = "TODO") TaskStatus status,
    @Schema(description = "Priority", example = "HIGH") TaskPriority priority,
    @Schema(description = "Optional due date", example = "2026-05-01") LocalDate dueDate,
    @Schema(description = "Creation timestamp (UTC)") Instant createdAt,
    @Schema(description = "Last update timestamp (UTC)") Instant updatedAt) {

  public static TaskResponse from(Task task) {
    return new TaskResponse(
        task.getId(),
        task.getTitle(),
        task.getDescription(),
        task.getStatus(),
        task.getPriority(),
        task.getDueDate(),
        task.getCreatedAt(),
        task.getUpdatedAt());
  }
}