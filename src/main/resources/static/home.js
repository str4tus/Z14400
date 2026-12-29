import { fetchAssignees, fetchTasks, getCurrentUsername, groupCsrfToken } from './task-api.js';
import { updateTaskStatus } from './task-api.js';
import { getNextTaskStatus } from './task-status-control.js';

import { createTaskListItem, sortTasks } from './task-item-view.js';
import { filterMyOpenTasks } from './task-item-view.js';

const groupList = document.querySelector('#group-list');
const groupError = document.querySelector('#group-error');
const createGroupForm = document.querySelector('#create-group-form');
const joinGroupForm = document.querySelector('#join-group-form');
const statusFilter = document.querySelector('#home-status-filter');
const assigneeFilter = document.querySelector('#home-assignee-filter');
const deadlineFilter = document.querySelector('#home-deadline-filter');
const sortFilter = document.querySelector('#home-sort');
const onlyMyOpenFilter = document.querySelector('#home-only-my-open-filter');
const TASK_POLL_INTERVAL_MS = 3000;
const expandedGroupIds = new Set();
const groupRows = new Map();
let groupLoadSequence = 0;
let taskLoadSequence = 0;
let homePollTimer = null;
const errorMessages = { taskStatus: '', group: '', load: '' };
let currentUsername = null;

// 定期同期では取得エラーだけを消し、操作に失敗したことを読み取れるようにする。
function updateErrorMessages(changes) {
  Object.assign(errorMessages, changes);
  const message = Object.values(errorMessages).filter(Boolean).join(' ');
  if (groupError.textContent !== message) groupError.textContent = message;
}

function clearLoadError() {
  updateErrorMessages({ load: '' });
}

function handleLoadError(error) {
  updateErrorMessages({ load: error.message });
}

function isGroupAccessError(error) {
  const status = error?.response?.status;
  return status === 404 || status === 403;
}

function getTaskFilters() {
  const filters = {};
  if (statusFilter.value) filters.status = statusFilter.value;
  if (assigneeFilter.value) filters.assignee = assigneeFilter.value;
  if (deadlineFilter.value) filters.deadlineFilter = deadlineFilter.value;
  if (sortFilter.value && sortFilter.value !== 'order') filters.sort = sortFilter.value;
  return filters;
}

async function loadGroups({ allowResync = true } = {}) {
  const sequence = ++groupLoadSequence;
  const [groupsResponse, assignees, username] = await Promise.all([
    fetch('/api/groups', { cache: 'no-store' }),
    fetchAssignees(),
    getCurrentUsername()
  ]);
  if (!groupsResponse.ok) throw new Error('グループ一覧を取得できませんでした');

  const groups = await groupsResponse.json();
  currentUsername = username;
  if (sequence !== groupLoadSequence) return;

  updateAssigneeOptions(assignees, username);
  syncGroupList(groups);

  if (expandedGroupIds.size === 0) {
    clearLoadError();
    return;
  }
  await loadExpandedTasks({ allowResync, username });
}

async function loadExpandedTasks({ allowResync = true, username = null } = {}) {
  const targetGroupIds = [...expandedGroupIds].filter((groupId) => groupRows.has(groupId));
  if (targetGroupIds.length === 0) {
    clearLoadError();
    return;
  }

  const sequence = ++taskLoadSequence;
  if (!username) {
    username = await getCurrentUsername();
  }
  currentUsername = username;
  try {
    const tasks = await fetchTasks(targetGroupIds, getTaskFilters());
    if (sequence !== taskLoadSequence) return;
    renderExpandedGroupTasks(tasks);
    clearLoadError();
  } catch (error) {
    if (sequence !== taskLoadSequence) return;
    if (allowResync && isGroupAccessError(error)) {
      await loadGroups({ allowResync: false });
      return;
    }
    throw error;
  }
}

function syncGroupList(groups) {
  if (groups.length === 0) {
    expandedGroupIds.clear();
    groupRows.clear();
    if (!groupList.querySelector('li[data-empty="true"]')) {
      const emptyItem = document.createElement('li');
      emptyItem.dataset.empty = 'true';
      emptyItem.textContent = '所属しているグループはありません。';
      groupList.replaceChildren(emptyItem);
    }
    return;
  }

  groupList.querySelector('li[data-empty="true"]')?.remove();

  const validGroupIds = new Set(groups.map((group) => String(group.id)));
  [...groupRows.entries()].forEach(([groupId, row]) => {
    if (!validGroupIds.has(groupId)) {
      row.item.remove();
      groupRows.delete(groupId);
      expandedGroupIds.delete(groupId);
    }
  });

  groups.forEach((group, index) => {
    const groupId = String(group.id);
    let row = groupRows.get(groupId);
    if (!row) {
      row = createGroupRow(group);
      groupRows.set(groupId, row);
    }

    if (row.link.textContent !== group.name) {
      row.link.textContent = group.name;
    }
    updateGroupSummary(row.summaryContainer, group);

    const isExpanded = expandedGroupIds.has(groupId);
    row.toggle.setAttribute('aria-expanded', String(isExpanded));
    row.toggle.textContent = isExpanded ? 'タスクを隠す' : 'タスクを表示';
    row.taskPanel.hidden = !isExpanded;

    if (groupList.children[index] !== row.item) {
      groupList.insertBefore(row.item, groupList.children[index] || null);
    }
  });
}

function createGroupRow(group) {
  const groupId = String(group.id);
  const item = document.createElement('li');
  item.dataset.groupId = groupId;

  const link = document.createElement('a');
  link.href = `/groups/${encodeURIComponent(group.id)}`;
  link.textContent = group.name;

  const taskPanelId = `group-tasks-${group.id}`;
  const toggle = document.createElement('button');
  toggle.type = 'button';
  toggle.textContent = 'タスクを表示';
  toggle.setAttribute('aria-expanded', 'false');
  toggle.setAttribute('aria-controls', taskPanelId);
  toggle.dataset.groupId = groupId;

  const summaryContainer = document.createElement('span');
  summaryContainer.classList.add('group-summary');

  const taskPanel = document.createElement('div');
  taskPanel.id = taskPanelId;
  taskPanel.hidden = true;

  const emptyMessage = document.createElement('p');
  emptyMessage.textContent = 'タスクはありません';

  const taskList = document.createElement('ul');
  taskList.classList.add('task-list');
  taskList.hidden = true;

  taskPanel.append(emptyMessage, taskList);

  toggle.addEventListener('click', () => {
    const isExpanded = toggle.getAttribute('aria-expanded') === 'true';
    toggle.setAttribute('aria-expanded', String(!isExpanded));
    toggle.textContent = isExpanded ? 'タスクを表示' : 'タスクを隠す';
    taskPanel.hidden = isExpanded;
    if (isExpanded) {
      expandedGroupIds.delete(groupId);
      taskLoadSequence++;
    } else {
      expandedGroupIds.add(groupId);
      loadExpandedTasks().catch(handleLoadError);
    }
  });

  item.append(link, toggle, summaryContainer, taskPanel);
  return { item, link, toggle, summaryContainer, taskPanel, emptyMessage, taskList };
}

function updateGroupSummary(summaryContainer, group) {
  const labels = [];
  const countLabel = document.createElement('span');
  countLabel.classList.add('group-task-count');
  countLabel.textContent = `タスク: ${group.taskCount ?? 0}件`;
  labels.push(countLabel);

  if (group.nearDeadlineCount > 0) {
    labels.push(createDeadlineLabel(`期限間近: ${group.nearDeadlineCount}件`, 'group-deadline-near'));
  }
  if (group.overdueCount > 0) {
    labels.push(createDeadlineLabel(`期限切れ: ${group.overdueCount}件`, 'group-deadline-overdue'));
  }
  summaryContainer.replaceChildren(...labels);
}

async function changeTaskStatus(task, nextStatus) {
  try {
    await updateTaskStatus(task.id, nextStatus);
  } catch (error) {
    updateErrorMessages({ taskStatus: error.message });
    await loadGroups({ allowResync: false }).catch(handleLoadError);
    return;
  }
  updateErrorMessages({ taskStatus: '' });
  refreshGroups();
}

function renderExpandedGroupTasks(tasks) {
  const deadlineCheckTime = Date.now();
  const tasksByGroupId = new Map();
  filterMyOpenTasks(tasks, currentUsername, onlyMyOpenFilter.checked).forEach((task) => {
    const groupId = String(task.groupId);
    if (!tasksByGroupId.has(groupId)) {
      tasksByGroupId.set(groupId, []);
    }
    tasksByGroupId.get(groupId).push(task);
  });

  expandedGroupIds.forEach((groupId) => {
    const row = groupRows.get(groupId);
    if (!row) return;
    const groupTasks = sortTasks(
      tasksByGroupId.get(groupId) || [],
      sortFilter.value,
      deadlineCheckTime
    );

    if (groupTasks.length === 0) {
      row.taskList.replaceChildren();
      row.taskList.hidden = true;
      row.emptyMessage.hidden = false;
    } else {
      row.emptyMessage.hidden = true;
      row.taskList.hidden = false;
      row.taskList.replaceChildren(
        ...groupTasks.map((task) => {
          const item = createTaskListItem(task, { now: deadlineCheckTime });
          const statusControl = item.querySelector('.task-status-control');
          const nextStatus = getNextTaskStatus(task.status);
          if (statusControl && task.assignee === currentUsername && nextStatus) {
            statusControl.disabled = false;
            statusControl.addEventListener('click', (event) => {
              event.preventDefault();
              changeTaskStatus(task, nextStatus);
            });
          }
          return item;
        })
      );
    }
  });
}

function updateAssigneeOptions(assignees, username) {
  const selectedAssignee = assigneeFilter.value;
  const optionValues = new Set([username, ...assignees].filter(Boolean));

  assigneeFilter.replaceChildren(new Option('すべて', ''));
  optionValues.forEach((assignee) => {
    assigneeFilter.append(new Option(assignee, assignee));
  });
  assigneeFilter.value = optionValues.has(selectedAssignee) ? selectedAssignee : '';
}

function createDeadlineLabel(text, className) {
  const label = document.createElement('span');
  label.classList.add('group-deadline-label', className);
  label.textContent = text;
  return label;
}

function refreshGroups() {
  loadGroups().catch(handleLoadError);
}

function pollHomeTasks() {
  if (document.visibilityState !== 'visible') return;
  refreshGroups();
}

function startHomePolling() {
  if (homePollTimer !== null || document.visibilityState !== 'visible') return;
  homePollTimer = window.setInterval(pollHomeTasks, TASK_POLL_INTERVAL_MS);
}

function stopHomePolling() {
  if (homePollTimer === null) return;
  window.clearInterval(homePollTimer);
  homePollTimer = null;
}

document.addEventListener('visibilitychange', () => {
  if (document.visibilityState === 'visible') {
    refreshGroups();
    startHomePolling();
  } else {
    stopHomePolling();
  }
});

window.addEventListener('pagehide', stopHomePolling);
window.addEventListener('pageshow', (event) => {
  if (event.persisted && document.visibilityState === 'visible') {
    refreshGroups();
  }
  startHomePolling();
});

createGroupForm.addEventListener('submit', async (event) => {
  event.preventDefault();
  updateErrorMessages({ group: '', load: '' });
  const values = Object.fromEntries(new FormData(createGroupForm));

  try {
    const response = await fetch('/api/groups', {
      method: 'POST',
      headers: {
        'Content-Type': 'application/json',
        'X-CSRF-TOKEN': await groupCsrfToken()
      },
      body: JSON.stringify(values)
    });
    if (!response.ok) throw new Error('グループの作成に失敗しました');
    createGroupForm.reset();
    await loadGroups();
  } catch (error) {
    updateErrorMessages({ group: error.message });
  }
});

joinGroupForm.addEventListener('submit', async (event) => {
  event.preventDefault();
  updateErrorMessages({ group: '', load: '' });
  const values = Object.fromEntries(new FormData(joinGroupForm));
  values.joinId = values.joinId.trim().toUpperCase();

  try {
    const response = await fetch('/api/groups/join', {
      method: 'POST',
      headers: {
        'Content-Type': 'application/json',
        'X-CSRF-TOKEN': await groupCsrfToken()
      },
      body: JSON.stringify(values)
    });
    if (!response.ok) {
      if (response.status === 409) throw new Error('すでに参加済みです');
      throw new Error(response.status === 404 ? '参加IDが無効です' : 'グループへの参加に失敗しました');
    }
    joinGroupForm.reset();
    await loadGroups();
  } catch (error) {
    updateErrorMessages({ group: error.message });
  }
});

[statusFilter, assigneeFilter, deadlineFilter, sortFilter].forEach((filter) => {
  filter.addEventListener('change', () => {
    refreshGroups();
  });
});

onlyMyOpenFilter.addEventListener('change', refreshGroups);

if (document.visibilityState === 'visible') {
  refreshGroups();
  startHomePolling();
}
