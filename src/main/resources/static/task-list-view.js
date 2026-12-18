import { getCurrentUsername, redirectForGroupAccessError } from './task-api.js';

const taskList = document.querySelector('#task-list');
const formError = document.querySelector('#form-error');
const assigneeFilter = document.querySelector('#filter-assignee');
const statusFilter = document.querySelector('#filter-status');
const deadlineFilter = document.querySelector('#filter-deadline');
const taskSort = document.querySelector('#sort-tasks');
const TASK_POLL_INTERVAL_MS = 3000;
const DEADLINE_WARNING_WINDOW_MS = 24 * 60 * 60 * 1000;

function formatTaskDateTime(task) {
  if (task.startAt === null && task.endAt === null) return '期限なし';
  const startAt = task.startAt ?? '期限なし';
  const endAt = task.endAt ?? '期限なし';
  return `${startAt} - ${endAt}`;
}

function getTaskDeadlineState(task, now = Date.now()) {
  if (!task.endAt) return '';
  const endAt = new Date(task.endAt).getTime();
  if (!Number.isFinite(endAt)) return '';
  if (now > endAt) return 'overdue';
  if (endAt - now < DEADLINE_WARNING_WINDOW_MS) return 'near-deadline';
  return '';
}

function updateAssigneeOptions(tasks, username) {
  const selectedAssignee = assigneeFilter.value;
  const assignees = new Set([username, ...tasks.map((task) => task.assignee)].filter(Boolean));
  if (selectedAssignee) assignees.add(selectedAssignee);

  const allOption = document.createElement('option');
  allOption.value = '';
  allOption.textContent = 'すべて';
  assigneeFilter.replaceChildren(allOption);
  assignees.forEach((assignee) => {
    const option = document.createElement('option');
    option.value = assignee;
    option.textContent = assignee;
    assigneeFilter.append(option);
  });
  assigneeFilter.value = selectedAssignee;
}

export function createTaskListView({ groupId, onEdit, onDelete }) {
  let taskLoadSequence = 0;
  let pollTimer = null;

  function renderTasks(tasks) {
    const now = Date.now();
    taskList.replaceChildren();
    tasks.forEach((task) => {
      const item = document.createElement('li');
      item.classList.add('task-item');
      const deadlineState = getTaskDeadlineState(task, now);
      if (deadlineState === 'overdue') {
        item.classList.add('task-overdue');
      }

      const nameSpan = document.createElement('span');
      nameSpan.classList.add('task-name');
      nameSpan.textContent = task.content;
      if (deadlineState === 'near-deadline') {
        nameSpan.classList.add('task-name-near-deadline');
      }

      const metaSpan = document.createElement('span');
      metaSpan.classList.add('task-meta');
      metaSpan.textContent = ` / 担当者: ${task.assignee} / 状態: ${task.status} / ${formatTaskDateTime(task)}`;

      item.append(nameSpan, metaSpan);

      const editButton = document.createElement('button');
      editButton.type = 'button';
      editButton.textContent = '編集';
      editButton.addEventListener('click', () => onEdit(task));
      item.append(' ', editButton);
      if (task.canDelete) {
        const deleteButton = document.createElement('button');
        deleteButton.type = 'button';
        deleteButton.textContent = '削除';
        deleteButton.addEventListener('click', () => onDelete(task.id));
        item.append(' ', deleteButton);
      }
      taskList.append(item);
    });
  }

  async function loadTasks() {
    if (!Number.isFinite(groupId)) {
      renderTasks([]);
      return;
    }
    const requestSequence = ++taskLoadSequence;
    const response = await fetch(`/api/tasks?groupId=${groupId}`, { cache: 'no-store' });
    if (requestSequence !== taskLoadSequence) return;
    if (!response.ok) {
      if (redirectForGroupAccessError(response)) return;
      throw new Error('一覧を取得できませんでした');
    }
    const allTasks = await response.json();
    const username = await getCurrentUsername();
    if (requestSequence !== taskLoadSequence) return;
    updateAssigneeOptions(allTasks, username);

    const params = new URLSearchParams({ groupId: String(groupId) });
    if (statusFilter.value) params.set('status', statusFilter.value);
    if (assigneeFilter.value) params.set('assignee', assigneeFilter.value);
    if (deadlineFilter.value) params.set('deadlineFilter', deadlineFilter.value);
    if (taskSort.value !== 'order') params.set('sort', taskSort.value);

    let tasks = allTasks;
    if (params.size > 1) {
      const filteredResponse = await fetch(`/api/tasks?${params}`, { cache: 'no-store' });
      if (requestSequence !== taskLoadSequence) return;
      if (!filteredResponse.ok) {
        if (redirectForGroupAccessError(filteredResponse)) return;
        throw new Error('一覧を取得できませんでした');
      }
      tasks = await filteredResponse.json();
    }
    if (requestSequence === taskLoadSequence) renderTasks(tasks);
  }

  function refresh() {
    loadTasks().catch((error) => {
      formError.textContent = error.message;
    });
  }

  function pollTasks() {
    if (document.visibilityState !== 'visible') return;
    refresh();
  }

  function startPolling() {
    if (pollTimer !== null || document.visibilityState !== 'visible') return;
    pollTimer = window.setInterval(pollTasks, TASK_POLL_INTERVAL_MS);
  }

  function stopPolling() {
    if (pollTimer === null) return;
    window.clearInterval(pollTimer);
    pollTimer = null;
  }

  function initialize() {
    document.querySelectorAll('#task-filters select').forEach((filter) => {
      filter.addEventListener('change', refresh);
    });
    document.addEventListener('visibilitychange', () => {
      if (document.visibilityState === 'visible') {
        refresh();
        startPolling();
      } else {
        stopPolling();
      }
    });
    window.addEventListener('pagehide', stopPolling);
    window.addEventListener('pageshow', startPolling);

    if (document.visibilityState === 'visible') {
      refresh();
      startPolling();
    }
  }

  return { initialize, loadTasks };
}
