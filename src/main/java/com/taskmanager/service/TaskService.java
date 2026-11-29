package com.taskmanager.service;

import com.taskmanager.domain.Task;
import com.taskmanager.domain.TaskPriority;
import com.taskmanager.domain.TaskStatus;
import com.taskmanager.dto.CreateTaskRequest;
import com.taskmanager.dto.TaskResponse;
import com.taskmanager.dto.UpdateTaskRequest;
import com.taskmanager.dto.UpdateTaskStatusRequest;
import com.taskmanager.exception.TaskNotFoundException;
import com.taskmanager.repository.TaskRepository;
import jakarta.persistence.criteria.Predicate;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class TaskService {

  private final TaskRepository taskRepository;

  public TaskService(TaskRepository taskRepository) {
    this.taskRepository = taskRepository;
  }

  @Transactional
  public TaskResponse create(CreateTaskRequest request) {
    Task task = new Task();
    task.setTitle(trimToNull(request.title()));
    task.setDescription(trimNullable(request.description()));
    task.setStatus(TaskStatus.TODO);
    task.setPriority(request.priority() != null ? request.priority() : TaskPriority.MEDIUM);
    task.setDueDate(request.dueDate());
    return TaskResponse.from(taskRepository.save(task));
  }

  @Transactional(readOnly = true)
  public List<TaskResponse> list(TaskStatus status, TaskPriority priority, String q) {
    Specification<Task> spec = buildFilterSpec(status, priority, q);
    Sort sort = Sort.by(Sort.Direction.DESC, "createdAt");
    return taskRepository.findAll(spec, sort).stream().map(TaskResponse::from).toList();
  }

  @Transactional(readOnly = true)
  public TaskResponse getById(UUID id) {
    return TaskResponse.from(
        taskRepository.findById(id).orElseThrow(() -> new TaskNotFoundException(id)));
  }

  @Transactional
  public TaskResponse update(UUID id, UpdateTaskRequest request) {
    Task task = taskRepository.findById(id).orElseThrow(() -> new TaskNotFoundException(id));
    task.applyMutableFields(
        trimToNull(request.title()),
        trimNullable(request.description()),
        request.status(),
        request.priority(),
        request.dueDate());
    return TaskResponse.from(taskRepository.save(task));
  }

  @Transactional
  public TaskResponse updateStatus(UUID id, UpdateTaskStatusRequest request) {
    Task task = taskRepository.findById(id).orElseThrow(() -> new TaskNotFoundException(id));
    task.setStatus(request.status());
    return TaskResponse.from(taskRepository.save(task));
  }

  @Transactional
  public void delete(UUID id) {
    if (!taskRepository.existsById(id)) {
      throw new TaskNotFoundException(id);
    }
    taskRepository.deleteById(id);
  }

  private static Specification<Task> buildFilterSpec(
      TaskStatus status, TaskPriority priority, String q) {
    return (root, query, cb) -> {
      List<Predicate> predicates = new ArrayList<>();
      if (status != null) {
        predicates.add(cb.equal(root.get("status"), status));
      }
      if (priority != null) {
        predicates.add(cb.equal(root.get("priority"), priority));
      }
      if (q != null && !q.isBlank()) {
        String pattern = "%" + q.trim().toLowerCase() + "%";
        predicates.add(
            cb.or(
                cb.like(cb.lower(root.get("title")), pattern),
                cb.like(cb.lower(root.get("description")), pattern)));
      }
      return predicates.isEmpty() ? cb.conjunction() : cb.and(predicates.toArray(Predicate[]::new));
    };
  }

  private static String trimToNull(String value) {
    if (value == null) {
      return null;
    }
    return value.trim();
  }

  private static String trimNullable(String value) {
    if (value == null) {
      return null;
    }
    String trimmed = value.trim();
    return trimmed.isEmpty() ? null : trimmed;
  }
}