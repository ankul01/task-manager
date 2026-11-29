package com.taskmanager.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.taskmanager.domain.Task;
import com.taskmanager.domain.TaskPriority;
import com.taskmanager.domain.TaskStatus;
import com.taskmanager.dto.CreateTaskRequest;
import com.taskmanager.dto.UpdateTaskRequest;
import com.taskmanager.dto.UpdateTaskStatusRequest;
import com.taskmanager.exception.TaskNotFoundException;
import com.taskmanager.repository.TaskRepository;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.test.util.ReflectionTestUtils;

@ExtendWith(MockitoExtension.class)
class TaskServiceTest {

  private static final UUID TASK_ID = UUID.fromString("550e8400-e29b-41d4-a716-446655440000");

  @Mock private TaskRepository taskRepository;

  private TaskService taskService;

  @BeforeEach
  void setUp() {
    taskService = new TaskService(taskRepository);
  }

  @Test
  void createAppliesDefaultsAndTrims() {
    when(taskRepository.save(any(Task.class)))
        .thenAnswer(
            inv -> {
              Task saved = inv.getArgument(0);
              ReflectionTestUtils.setField(saved, "id", TASK_ID);
              Instant now = Instant.parse("2026-01-01T00:00:00Z");
              ReflectionTestUtils.setField(saved, "createdAt", now);
              ReflectionTestUtils.setField(saved, "updatedAt", now);
              return saved;
            });

    var response =
        taskService.create(
            new CreateTaskRequest("  Title  ", "  Desc  ", TaskPriority.HIGH, LocalDate.of(2026, 5, 1)));

    assertThat(response.title()).isEqualTo("Title");
    assertThat(response.description()).isEqualTo("Desc");
    assertThat(response.status()).isEqualTo(TaskStatus.TODO);
    assertThat(response.priority()).isEqualTo(TaskPriority.HIGH);
    assertThat(response.dueDate()).isEqualTo(LocalDate.of(2026, 5, 1));
  }

  @Test
  void createDefaultsPriorityToMedium() {
    when(taskRepository.save(any(Task.class)))
        .thenAnswer(
            inv -> {
              Task saved = inv.getArgument(0);
              ReflectionTestUtils.setField(saved, "id", TASK_ID);
              Instant now = Instant.parse("2026-01-01T00:00:00Z");
              ReflectionTestUtils.setField(saved, "createdAt", now);
              ReflectionTestUtils.setField(saved, "updatedAt", now);
              return saved;
            });

    var response = taskService.create(new CreateTaskRequest("Title", null, null, null));

    assertThat(response.priority()).isEqualTo(TaskPriority.MEDIUM);
    assertThat(response.status()).isEqualTo(TaskStatus.TODO);
  }

  @Test
  void updatePreservesIdAndCreatedAt() {
    Task existing = sampleTask(TASK_ID);
    Instant created = existing.getCreatedAt();
    when(taskRepository.findById(TASK_ID)).thenReturn(Optional.of(existing));
    when(taskRepository.save(any(Task.class))).thenAnswer(inv -> inv.getArgument(0));

    var response =
        taskService.update(
            TASK_ID,
            new UpdateTaskRequest(
                "New title", "New desc", TaskStatus.DONE, TaskPriority.HIGH, null));

    assertThat(response.id()).isEqualTo(TASK_ID);
    assertThat(response.createdAt()).isEqualTo(created);
    assertThat(response.title()).isEqualTo("New title");
  }

  @Test
  void updateStatusChangesStatusOnly() {
    Task existing = sampleTask(TASK_ID);
    when(taskRepository.findById(TASK_ID)).thenReturn(Optional.of(existing));
    when(taskRepository.save(any(Task.class))).thenAnswer(inv -> inv.getArgument(0));

    var response =
        taskService.updateStatus(TASK_ID, new UpdateTaskStatusRequest(TaskStatus.DONE));

    assertThat(response.status()).isEqualTo(TaskStatus.DONE);
    assertThat(response.title()).isEqualTo("Sample");
  }

  @Test
  void getByIdThrowsWhenMissing() {
    UUID missing = UUID.randomUUID();
    when(taskRepository.findById(missing)).thenReturn(Optional.empty());
    assertThatThrownBy(() -> taskService.getById(missing))
        .isInstanceOf(TaskNotFoundException.class);
  }

  @Test
  void listUsesSpecificationAndSort() {
    Task task = sampleTask(TASK_ID);
    when(taskRepository.findAll(any(Specification.class), any(Sort.class))).thenReturn(List.of(task));

    var results = taskService.list(TaskStatus.TODO, TaskPriority.HIGH, "release");

    assertThat(results).hasSize(1);
    assertThat(results.getFirst().title()).isEqualTo("Sample");

    ArgumentCaptor<Sort> sortCaptor = ArgumentCaptor.forClass(Sort.class);
    verify(taskRepository).findAll(any(Specification.class), sortCaptor.capture());
    assertThat(sortCaptor.getValue().getOrderFor("createdAt").getDirection())
        .isEqualTo(Sort.Direction.DESC);
  }

  private static Task sampleTask(UUID id) {
    Task task = new Task();
    task.setTitle("Sample");
    task.setDescription("D");
    task.setStatus(TaskStatus.TODO);
    task.setPriority(TaskPriority.MEDIUM);
    ReflectionTestUtils.setField(task, "id", id);
    Instant ts = Instant.parse("2020-01-01T00:00:00Z");
    ReflectionTestUtils.setField(task, "createdAt", ts);
    ReflectionTestUtils.setField(task, "updatedAt", ts);
    return task;
  }
}