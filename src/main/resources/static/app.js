(function () {
  "use strict";

  const API = "/api/tasks";
  let allTasks = [];
  let searchDebounce = null;

  const el = {
    form: document.getElementById("task-form"),
    editId: document.getElementById("edit-id"),
    title: document.getElementById("title"),
    description: document.getElementById("description"),
    priority: document.getElementById("priority"),
    status: document.getElementById("status"),
    statusField: document.getElementById("status-field"),
    dueDate: document.getElementById("dueDate"),
    submitBtn: document.getElementById("submit-btn"),
    cancelEdit: document.getElementById("cancel-edit"),
    titleError: document.getElementById("title-error"),
    descriptionError: document.getElementById("description-error"),
    filterStatus: document.getElementById("filter-status"),
    filterPriority: document.getElementById("filter-priority"),
    searchQ: document.getElementById("search-q"),
    taskList: document.getElementById("task-list"),
    emptyState: document.getElementById("empty-state"),
    loading: document.getElementById("loading"),
    errorBanner: document.getElementById("error-banner"),
    errorText: document.getElementById("error-text"),
    errorRetry: document.getElementById("error-retry"),
    errorDismiss: document.getElementById("error-dismiss"),
    countTodo: document.getElementById("count-todo"),
    countInProgress: document.getElementById("count-in-progress"),
    countDone: document.getElementById("count-done"),
  };

  function setText(node, text) {
    node.textContent = text == null ? "" : String(text);
  }

  function showError(message) {
    setText(el.errorText, message);
    el.errorBanner.classList.remove("hidden");
  }

  function hideError() {
    el.errorBanner.classList.add("hidden");
    setText(el.errorText, "");
  }

  function clearFieldErrors() {
    el.titleError.classList.add("hidden");
    el.descriptionError.classList.add("hidden");
    setText(el.titleError, "");
    setText(el.descriptionError, "");
  }

  function applyProblemDetailErrors(body) {
    clearFieldErrors();
    const errors = body && body.errors;
    if (!errors) {
      return;
    }
    if (errors.title) {
      setText(el.titleError, errors.title);
      el.titleError.classList.remove("hidden");
    }
    if (errors.description) {
      setText(el.descriptionError, errors.description);
      el.descriptionError.classList.remove("hidden");
    }
  }

  async function apiFetch(url, options) {
    const response = await fetch(url, {
      ...options,
      headers: {
        "Content-Type": "application/json",
        ...(options && options.headers),
      },
    });
    if (!response.ok) {
      let body = null;
      try {
        body = await response.json();
      } catch (_e) {
        /* ignore */
      }
      const err = new Error(
        (body && (body.detail || body.title)) || "Request failed (" + response.status + ")"
      );
      err.status = response.status;
      err.body = body;
      throw err;
    }
    if (response.status === 204) {
      return null;
    }
    return response.json();
  }

  function buildQuery() {
    const params = new URLSearchParams();
    if (el.filterStatus.value) {
      params.set("status", el.filterStatus.value);
    }
    if (el.filterPriority.value) {
      params.set("priority", el.filterPriority.value);
    }
    const q = el.searchQ.value.trim();
    if (q) {
      params.set("q", q);
    }
    const qs = params.toString();
    return qs ? API + "?" + qs : API;
  }

  function updateSummary(tasks) {
    const counts = { TODO: 0, IN_PROGRESS: 0, DONE: 0 };
    tasks.forEach((t) => {
      if (counts[t.status] !== undefined) {
        counts[t.status] += 1;
      }
    });
    setText(el.countTodo, "TODO: " + counts.TODO);
    setText(el.countInProgress, "IN_PROGRESS: " + counts.IN_PROGRESS);
    setText(el.countDone, "DONE: " + counts.DONE);
  }

  function isOverdue(task) {
    if (!task.dueDate || task.status === "DONE") {
      return false;
    }
    const due = new Date(task.dueDate + "T00:00:00");
    const today = new Date();
    today.setHours(0, 0, 0, 0);
    return due < today;
  }

  function formatDueDate(isoDate) {
    if (!isoDate) {
      return "";
    }
    try {
      return new Date(isoDate + "T00:00:00").toLocaleDateString();
    } catch (_e) {
      return isoDate;
    }
  }

  function createStatusSelect(task) {
    const select = document.createElement("select");
    select.className = "status-select";
    select.setAttribute("aria-label", "Change status for " + task.title);
    ["TODO", "IN_PROGRESS", "DONE"].forEach((s) => {
      const opt = document.createElement("option");
      opt.value = s;
      setText(opt, s.replace("_", " "));
      if (task.status === s) {
        opt.selected = true;
      }
      select.appendChild(opt);
    });
    select.addEventListener("change", async () => {
      select.disabled = true;
      try {
        await apiFetch(API + "/" + task.id + "/status", {
          method: "PATCH",
          body: JSON.stringify({ status: select.value }),
        });
        hideError();
        await refreshList();
      } catch (err) {
        select.value = task.status;
        showError(err.message);
      } finally {
        select.disabled = false;
      }
    });
    return select;
  }

  function renderTaskCard(task) {
    const li = document.createElement("li");
    li.className = "task-card";
    li.dataset.taskId = task.id;

    const header = document.createElement("div");
    header.className = "task-card-header";

    const title = document.createElement("h3");
    title.className = "task-title";
    setText(title, task.title);
    header.appendChild(title);

    const prio = document.createElement("span");
    prio.className = "priority " + task.priority;
    setText(prio, task.priority);
    header.appendChild(prio);

    li.appendChild(header);

    if (task.description) {
      const desc = document.createElement("p");
      desc.className = "task-desc";
      setText(desc, task.description);
      li.appendChild(desc);
    }

    const meta = document.createElement("div");
    meta.className = "task-meta";
    const statusLabel = document.createElement("span");
    setText(statusLabel, "Status: " + task.status.replace("_", " "));
    meta.appendChild(statusLabel);

    if (task.dueDate) {
      const due = document.createElement("span");
      due.className = "due-date" + (isOverdue(task) ? " overdue" : "");
      setText(due, "Due: " + formatDueDate(task.dueDate) + (isOverdue(task) ? " (overdue)" : ""));
      meta.appendChild(due);
    }
    li.appendChild(meta);

    const actions = document.createElement("div");
    actions.className = "task-actions";
    actions.appendChild(createStatusSelect(task));

    const editBtn = document.createElement("button");
    editBtn.type = "button";
    editBtn.className = "btn btn-secondary";
    setText(editBtn, "Edit");
    editBtn.addEventListener("click", () => startEdit(task));
    actions.appendChild(editBtn);

    const deleteBtn = document.createElement("button");
    deleteBtn.type = "button";
    deleteBtn.className = "btn btn-danger";
    setText(deleteBtn, "Delete");
    deleteBtn.addEventListener("click", async () => {
      if (!window.confirm('Delete task "' + task.title + '"?')) {
        return;
      }
      deleteBtn.disabled = true;
      try {
        await apiFetch(API + "/" + task.id, { method: "DELETE" });
        hideError();
        await refreshList();
      } catch (err) {
        showError(err.message);
      } finally {
        deleteBtn.disabled = false;
      }
    });
    actions.appendChild(deleteBtn);

    li.appendChild(actions);
    return li;
  }

  function renderList(tasks) {
    el.taskList.replaceChildren();
    const hasFilters =
      el.filterStatus.value || el.filterPriority.value || el.searchQ.value.trim();

    if (tasks.length === 0) {
      el.emptyState.classList.remove("hidden");
      if (allTasks.length === 0 && !hasFilters) {
        setText(el.emptyState, "No tasks yet. Create your first task above.");
      } else {
        setText(el.emptyState, "No tasks match the current filters.");
      }
      return;
    }

    el.emptyState.classList.add("hidden");
    tasks.forEach((task) => el.taskList.appendChild(renderTaskCard(task)));
  }

  function setLoading(on) {
    el.loading.classList.toggle("hidden", !on);
    el.submitBtn.disabled = on;
  }

  async function refreshList() {
    setLoading(true);
    hideError();
    try {
      const hasFilters =
        el.filterStatus.value || el.filterPriority.value || el.searchQ.value.trim();
      let filtered;
      if (hasFilters) {
        const [filteredResult, all] = await Promise.all([
          apiFetch(buildQuery()),
          apiFetch(API),
        ]);
        filtered = filteredResult;
        allTasks = all;
        updateSummary(allTasks);
      } else {
        filtered = await apiFetch(buildQuery());
        allTasks = filtered;
        updateSummary(allTasks);
      }
      renderList(filtered);
    } catch (err) {
      showError(err.message);
    } finally {
      setLoading(false);
    }
  }

  function resetForm() {
    el.editId.value = "";
    el.form.reset();
    el.priority.value = "MEDIUM";
    el.statusField.classList.add("hidden");
    el.cancelEdit.classList.add("hidden");
    setText(el.submitBtn, "Add task");
    clearFieldErrors();
  }

  function startEdit(task) {
    el.editId.value = task.id;
    el.title.value = task.title || "";
    el.description.value = task.description || "";
    el.priority.value = task.priority;
    el.status.value = task.status;
    el.statusField.classList.remove("hidden");
    el.dueDate.value = task.dueDate || "";
    el.cancelEdit.classList.remove("hidden");
    setText(el.submitBtn, "Save changes");
    clearFieldErrors();
    el.title.focus();
    window.scrollTo({ top: 0, behavior: "smooth" });
  }

  el.form.addEventListener("submit", async (e) => {
    e.preventDefault();
    clearFieldErrors();
    hideError();

    const id = el.editId.value;
    const payload = {
      title: el.title.value,
      description: el.description.value || null,
      priority: el.priority.value,
    };
    if (el.dueDate.value) {
      payload.dueDate = el.dueDate.value;
    } else if (!id) {
      payload.dueDate = null;
    }

    el.submitBtn.disabled = true;
    try {
      if (id) {
        payload.status = el.status.value;
        if (!el.dueDate.value) {
          payload.dueDate = null;
        }
        await apiFetch(API + "/" + id, {
          method: "PUT",
          body: JSON.stringify(payload),
        });
      } else {
        await apiFetch(API, {
          method: "POST",
          body: JSON.stringify(payload),
        });
      }
      resetForm();
      await refreshList();
    } catch (err) {
      if (err.body) {
        applyProblemDetailErrors(err.body);
      }
      showError(err.message);
    } finally {
      el.submitBtn.disabled = false;
    }
  });

  el.cancelEdit.addEventListener("click", resetForm);

  el.filterStatus.addEventListener("change", refreshList);
  el.filterPriority.addEventListener("change", refreshList);
  el.searchQ.addEventListener("input", () => {
    window.clearTimeout(searchDebounce);
    searchDebounce = window.setTimeout(refreshList, 300);
  });

  el.errorRetry.addEventListener("click", refreshList);
  el.errorDismiss.addEventListener("click", hideError);

  refreshList();
})();