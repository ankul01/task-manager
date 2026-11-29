package com.taskmanager.dto;

import com.taskmanager.domain.TaskPriority;
import com.taskmanager.domain.TaskStatus;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.LocalDate;

@Schema(description = "Payload to update an existing task")
public record UpdateTaskRequest(
    @Schema(
            description = "Updated task title",
            example = "Ship release",
            requiredMode = Schema.RequiredMode.REQUIRED)
        @NotBlank
        @Size(max = 120)
        String title,
    @Schema(description = "Updated description") @Size(max = 1000) String description,
    @Schema(description = "Workflow status", example = "IN_PROGRESS") @NotNull TaskStatus status,
    @Schema(description = "Priority level", example = "HIGH") @NotNull TaskPriority priority,
    @Schema(description = "Optional due date", example = "2026-05-01") LocalDate dueDate) {}