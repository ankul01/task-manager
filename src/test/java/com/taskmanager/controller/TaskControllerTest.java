package com.taskmanager.controller;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.taskmanager.domain.TaskPriority;
import com.taskmanager.domain.TaskStatus;
import com.taskmanager.dto.TaskResponse;
import com.taskmanager.exception.GlobalExceptionHandler;
import com.taskmanager.exception.TaskNotFoundException;
import com.taskmanager.service.TaskService;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(TaskController.class)
@Import(GlobalExceptionHandler.class)
class TaskControllerTest {

  private static final UUID TASK_ID = UUID.fromString("550e8400-e29b-41d4-a716-446655440000");

  @Autowired private MockMvc mockMvc;

  @MockBean private TaskService taskService;

  @Test
  void createReturns201() throws Exception {
    Instant now = Instant.parse("2026-01-01T12:00:00Z");
    when(taskService.create(any()))
        .thenReturn(
            new TaskResponse(
                TASK_ID,
                "T",
                "D",
                TaskStatus.TODO,
                TaskPriority.HIGH,
                LocalDate.parse("2026-05-01"),
                now,
                now));

    mockMvc
        .perform(
            post("/api/tasks")
                .contentType(MediaType.APPLICATION_JSON)
                .content(
                    "{\"title\":\"T\",\"description\":\"D\",\"priority\":\"HIGH\",\"dueDate\":\"2026-05-01\"}"))
        .andExpect(status().isCreated())
        .andExpect(header().exists("Location"))
        .andExpect(jsonPath("$.id").value(TASK_ID.toString()))
        .andExpect(jsonPath("$.status").value("TODO"));
  }

  @Test
  void createBlankTitleReturns400() throws Exception {
    mockMvc
        .perform(
            post("/api/tasks").contentType(MediaType.APPLICATION_JSON).content("{\"title\":\"\"}"))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.errors.title").exists());
  }

  @Test
  void createTitleTooLongReturns400() throws Exception {
    String longTitle = "x".repeat(121);
    mockMvc
        .perform(
            post("/api/tasks")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"title\":\"" + longTitle + "\"}"))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.errors.title").exists());
  }

  @Test
  void listReturnsTasks() throws Exception {
    Instant now = Instant.parse("2026-01-01T12:00:00Z");
    when(taskService.list(TaskStatus.TODO, null, null))
        .thenReturn(
            List.of(
                new TaskResponse(
                    TASK_ID,
                    "Task",
                    null,
                    TaskStatus.TODO,
                    TaskPriority.MEDIUM,
                    null,
                    now,
                    now)));

    mockMvc
        .perform(get("/api/tasks").param("status", "TODO"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$[0].title").value("Task"));
    verify(taskService).list(TaskStatus.TODO, null, null);
  }

  @Test
  void getByIdNotFound() throws Exception {
    when(taskService.getById(TASK_ID)).thenThrow(new TaskNotFoundException(TASK_ID));
    mockMvc.perform(get("/api/tasks/" + TASK_ID)).andExpect(status().isNotFound());
  }

  @Test
  void getByIdInvalidUuidReturns400() throws Exception {
    mockMvc.perform(get("/api/tasks/not-a-uuid")).andExpect(status().isBadRequest());
  }

  @Test
  void deleteReturns204() throws Exception {
    mockMvc.perform(delete("/api/tasks/" + TASK_ID)).andExpect(status().isNoContent());
    verify(taskService).delete(TASK_ID);
  }

  @Test
  void deleteNotFound() throws Exception {
    UUID missing = UUID.fromString("660e8400-e29b-41d4-a716-446655440001");
    doThrow(new TaskNotFoundException(missing)).when(taskService).delete(missing);
    mockMvc.perform(delete("/api/tasks/" + missing)).andExpect(status().isNotFound());
  }

  @Test
  void putUpdatesTask() throws Exception {
    Instant now = Instant.parse("2026-01-01T12:00:00Z");
    when(taskService.update(eq(TASK_ID), any()))
        .thenReturn(
            new TaskResponse(
                TASK_ID,
                "Updated",
                "D",
                TaskStatus.IN_PROGRESS,
                TaskPriority.HIGH,
                null,
                now,
                now));

    mockMvc
        .perform(
            put("/api/tasks/" + TASK_ID)
                .contentType(MediaType.APPLICATION_JSON)
                .content(
                    "{\"title\":\"Updated\",\"description\":\"D\","
                        + "\"status\":\"IN_PROGRESS\",\"priority\":\"HIGH\"}"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.title").value("Updated"))
        .andExpect(jsonPath("$.updatedAt").exists());
  }

  @Test
  void patchStatusUpdatesTask() throws Exception {
    Instant now = Instant.parse("2026-01-01T12:00:00Z");
    when(taskService.updateStatus(eq(TASK_ID), any()))
        .thenReturn(
            new TaskResponse(
                TASK_ID,
                "Task",
                null,
                TaskStatus.DONE,
                TaskPriority.MEDIUM,
                null,
                now,
                now));

    mockMvc
        .perform(
            patch("/api/tasks/" + TASK_ID + "/status")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"status\":\"DONE\"}"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.status").value("DONE"));
  }

  @Test
  void patchStatusInvalidEnumReturns400() throws Exception {
    mockMvc
        .perform(
            patch("/api/tasks/" + TASK_ID + "/status")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"status\":\"INVALID\"}"))
        .andExpect(status().isBadRequest());
  }
}