import { fetchTasks, getCurrentUsername, redirectForGroupAccessError } from './task-api.js';
import { updateTaskStatus } from './task-api.js';
import { createTaskListItem } from './task-item-view.js';
import { getNextTaskStatus } from './task-status-control.js';
import { filterMyOpenTasks } from './task-item-view.js';

const taskList = document.querySelector('#task-list');
const formError = document.querySelector('#form-error');
const assigneeFilter = document.querySelector('#filter-assignee');
const statusFilter = document.querySelector('#filter-status');
const deadlineFilter = document.querySelector('#filter-deadline');
const taskSort = document.querySelector('#sort-tasks');
const onlyMyOpenFilter = document.querySelector('#only-my-open-filter');
const TASK_POLL_INTERVAL_MS = 3000;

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

  function renderTasks(tasks, username) {
    const now = Date.now();
    taskList.replaceChildren();
    filterMyOpenTasks(tasks, username, onlyMyOpenFilter.checked).forEach((task) => {
      const item = createTaskListItem(task, { now, onEdit, onDelete });
      const statusControl = item.querySelector('.task-status-control');
      const nextStatus = getNextTaskStatus(task.status);
      if (statusControl && task.assignee === username && nextStatus) {
        statusControl.disabled = false;
        statusControl.addEventListener('click', (event) => {
          event.preventDefault();
          (async () => {
            try {
              await updateTaskStatus(task.id, nextStatus);
              formError.textContent = '';
              refresh();
            } catch (error) {
              formError.textContent = error.message;
              refresh();
            }
          })();
        });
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
    let allTasks;
    try {
      allTasks = await fetchTasks(groupId);
    } catch (error) {
      if (requestSequence !== taskLoadSequence) return;
      if (error.response && redirectForGroupAccessError(error.response)) return;
      throw error;
    }
    if (requestSequence !== taskLoadSequence) return;

    const username = await getCurrentUsername();
    if (requestSequence !== taskLoadSequence) return;
    updateAssigneeOptions(allTasks, username);

    const filters = {};
    if (statusFilter.value) filters.status = statusFilter.value;
    if (assigneeFilter.value) filters.assignee = assigneeFilter.value;
    if (deadlineFilter.value) filters.deadlineFilter = deadlineFilter.value;
    if (taskSort.value !== 'order') filters.sort = taskSort.value;

    let tasks = allTasks;
    if (Object.keys(filters).length > 0) {
      try {
        tasks = await fetchTasks(groupId, filters);
      } catch (error) {
        if (requestSequence !== taskLoadSequence) return;
        if (error.response && redirectForGroupAccessError(error.response)) return;
        throw error;
      }
      if (requestSequence !== taskLoadSequence) return;
    }
    if (requestSequence === taskLoadSequence) renderTasks(tasks, username);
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
    onlyMyOpenFilter.addEventListener('change', refresh);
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
