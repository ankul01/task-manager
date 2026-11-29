package com.taskmanager.dto;

import com.taskmanager.domain.TaskStatus;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;

@Schema(description = "Payload to transition task status")
public record UpdateTaskStatusRequest(
    @Schema(description = "New status", example = "DONE", requiredMode = Schema.RequiredMode.REQUIRED)
        @NotNull
        TaskStatus status) {}