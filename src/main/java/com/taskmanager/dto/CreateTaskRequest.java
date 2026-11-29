package com.taskmanager.dto;

import com.taskmanager.domain.TaskPriority;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.time.LocalDate;

@Schema(description = "Payload to create a new task")
public record CreateTaskRequest(
    @Schema(
            description = "Short task title",
            example = "Prepare release",
            requiredMode = Schema.RequiredMode.REQUIRED)
        @NotBlank
        @Size(max = 120)
        String title,
    @Schema(description = "Optional longer description", example = "Tag v1.0") @Size(max = 1000)
        String description,
    @Schema(description = "Priority level", example = "HIGH") TaskPriority priority,
    @Schema(description = "Optional due date (ISO-8601)", example = "2026-05-01") LocalDate dueDate) {}