import { csrfToken } from './task-api.js';
import { createAssigneeCombobox } from './assignee-combobox.js';

const listZone = document.querySelector('#task-list-zone');
const createZone = document.querySelector('#task-create-zone');
const form = document.querySelector('#task-form');
const formError = document.querySelector('#form-error');
const formTitle = document.querySelector('#task-form-title');
const submitTask = document.querySelector('#submit-task');
const assigneeInput = document.querySelector('#task-assignee');
const assigneeOptions = document.querySelector('#assignee-options');
const assigneeCombobox = createAssigneeCombobox(assigneeInput, assigneeOptions);

function showCreateZone() {
  listZone.hidden = true;
  createZone.hidden = false;
}

function showListZone() {
  createZone.hidden = true;
  listZone.hidden = false;
}

function formatDateTimeInput(value) {
  if (!value) return '';
  return value.length >= 16 ? value.slice(0, 16) : value;
}

export function initializeTaskForm({ groupId, loadTasks }) {
  let editingTaskId = null;

  function resetForm() {
    editingTaskId = null;
    formError.textContent = '';
    form.reset();
    formTitle.textContent = 'タスク登録';
    submitTask.textContent = '登録';
    assigneeCombobox.close();
  }

  function startEdit(task) {
    editingTaskId = task.id;
    formError.textContent = '';
    formTitle.textContent = 'タスク編集';
    submitTask.textContent = '更新';
    form.elements.content.value = task.content;
    form.elements.assignee.value = task.assignee;
    form.elements.status.value = task.status;
    form.elements.startAt.value = formatDateTimeInput(task.startAt);
    form.elements.endAt.value = formatDateTimeInput(task.endAt);
    assigneeCombobox.close();
    showCreateZone();
  }

  async function deleteTask(id) {
    formError.textContent = '';
    try {
      const response = await fetch(`/api/tasks/${id}`, {
        method: 'DELETE',
        headers: { 'X-CSRF-TOKEN': await csrfToken() }
      });
      if (!response.ok) {
        throw new Error(response.status === 403 ? '作成者または管理者だけが削除できます' : '削除に失敗しました');
      }
      await loadTasks();
    } catch (error) {
      formError.textContent = error.message;
    }
  }

  document.querySelector('#show-create').addEventListener('click', () => {
    resetForm();
    showCreateZone();
  });

  document.querySelector('#cancel-create').addEventListener('click', () => {
    resetForm();
    showListZone();
  });

  form.addEventListener('submit', async (event) => {
    event.preventDefault();
    formError.textContent = '';
    const values = Object.fromEntries(new FormData(form));
    values.groupId = groupId;
    values.startAt = values.startAt === '' ? null : values.startAt;
    values.endAt = values.endAt === '' ? null : values.endAt;
    try {
      const isCreate = editingTaskId === null;
      const response = await fetch(isCreate ? '/api/tasks' : `/api/tasks/${editingTaskId}`, {
        method: isCreate ? 'POST' : 'PUT',
        headers: {
          'Content-Type': 'application/json',
          'X-CSRF-TOKEN': await csrfToken()
        },
        body: JSON.stringify(values)
      });
      if (!response.ok) {
        if (response.status === 400) throw new Error('終了日時は開始日時以降にしてください');
        throw new Error('登録に失敗しました');
      }
      resetForm();
      await loadTasks();
      showListZone();
    } catch (error) {
      formError.textContent = error.message;
    }
  });

  form.elements.startAt.required = false;
  form.elements.endAt.required = false;

  return { startEdit, deleteTask, assigneeCombobox };
}
