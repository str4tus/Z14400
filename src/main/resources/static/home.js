const groupList = document.querySelector('#group-list');
const groupError = document.querySelector('#group-error');
const createGroupForm = document.querySelector('#create-group-form');
const joinGroupForm = document.querySelector('#join-group-form');
const statusFilter = document.querySelector('#home-status-filter');
const assigneeFilter = document.querySelector('#home-assignee-filter');
const deadlineFilter = document.querySelector('#home-deadline-filter');
const sortFilter = document.querySelector('#home-sort');
const TASK_POLL_INTERVAL_MS = 3000;
const DEADLINE_WARNING_WINDOW_MS = 24 * 60 * 60 * 1000;
let expandedGroupIds = new Set();
let loadSequence = 0;
let homePollTimer = null;

async function getGroupCsrfToken() {
  const response = await fetch('/api/groups/csrf');
  if (!response.ok) throw new Error('操作の準備に失敗しました');
  return (await response.json()).token;
}

async function loadGroups() {
  const sequence = ++loadSequence;
  expandedGroupIds = new Set(
    [...groupList.querySelectorAll('button[aria-expanded="true"]')]
      .map((button) => button.dataset.groupId)
  );
  const [groupsResponse, allTasksResponse, currentUserResponse, tasksResponse] = await Promise.all([
    fetch('/api/groups', { cache: 'no-store' }),
    fetch('/api/tasks/home', { cache: 'no-store' }),
    fetch('/api/tasks/current-user', { cache: 'no-store' }),
    fetchHomeTasksWithFilters()
  ]);
  if (!groupsResponse.ok) throw new Error('グループ一覧を取得できませんでした');
  if (!allTasksResponse.ok) throw new Error('担当者一覧を取得できませんでした');
  if (!currentUserResponse.ok) throw new Error('ログインユーザーを取得できませんでした');
  if (!tasksResponse.ok) throw new Error('タスク一覧を取得できませんでした');

  const groups = await groupsResponse.json();
  const allGroupedTasks = await allTasksResponse.json();
  const currentUser = await currentUserResponse.json();
  const groupedTasks = await tasksResponse.json();
  if (sequence !== loadSequence) return;
  updateAssigneeOptions(allGroupedTasks, currentUser.username);
  const deadlineCheckTime = Date.now();
  const tasksByGroupId = new Map(
    groupedTasks.map((entry) => [String(entry.groupId), entry.tasks])
  );
  const deadlineStatesByGroupId = new Map(
    allGroupedTasks.map((entry) => [
      String(entry.groupId),
      new Set(entry.tasks
        .map((task) => getTaskDeadlineState(task, deadlineCheckTime))
        .filter(Boolean))
    ])
  );
  groupList.replaceChildren();
  if (groups.length === 0) {
    const emptyItem = document.createElement('li');
    emptyItem.textContent = '所属しているグループはありません。';
    groupList.append(emptyItem);
    return;
  }

  groups.forEach((group) => {
    const item = document.createElement('li');
    const link = document.createElement('a');
    link.href = `/groups/${encodeURIComponent(group.id)}`;
    link.textContent = group.name;

    const taskPanelId = `group-tasks-${group.id}`;
    const toggle = document.createElement('button');
    toggle.type = 'button';
    toggle.textContent = 'タスクを表示';
    toggle.setAttribute('aria-expanded', 'false');
    toggle.setAttribute('aria-controls', taskPanelId);
    toggle.dataset.groupId = String(group.id);

    const taskPanel = document.createElement('div');
    taskPanel.id = taskPanelId;
    taskPanel.hidden = true;
    const isExpanded = expandedGroupIds.has(String(group.id));
    toggle.setAttribute('aria-expanded', String(isExpanded));
    toggle.textContent = isExpanded ? 'タスクを隠す' : 'タスクを表示';
    taskPanel.hidden = !isExpanded;
    const deadlineStates = deadlineStatesByGroupId.get(String(group.id)) || new Set();
    const deadlineLabels = [];
    if (deadlineStates.has('near-deadline')) {
      deadlineLabels.push(createDeadlineLabel('期限間近', 'group-deadline-near'));
    }
    if (deadlineStates.has('overdue')) {
      deadlineLabels.push(createDeadlineLabel('期限切れ', 'group-deadline-overdue'));
    }

    const tasks = [...(tasksByGroupId.get(String(group.id)) || [])]
      .sort((first, second) =>
        getTaskPriority(first, deadlineCheckTime) - getTaskPriority(second, deadlineCheckTime));
    if (tasks.length === 0) {
      const emptyMessage = document.createElement('p');
      emptyMessage.textContent = 'タスクはありません';
      taskPanel.append(emptyMessage);
    } else {
      const taskList = document.createElement('ul');
      tasks.forEach((task) => taskList.append(createTaskItem(task)));
      taskPanel.append(taskList);
    }

    toggle.addEventListener('click', () => {
      const isExpanded = toggle.getAttribute('aria-expanded') === 'true';
      toggle.setAttribute('aria-expanded', String(!isExpanded));
      toggle.textContent = isExpanded ? 'タスクを表示' : 'タスクを隠す';
      taskPanel.hidden = isExpanded;
      if (isExpanded) {
        expandedGroupIds.delete(String(group.id));
      } else {
        expandedGroupIds.add(String(group.id));
      }
    });

    item.append(link, toggle, ...deadlineLabels, taskPanel);
    groupList.append(item);
  });
}

function fetchHomeTasksWithFilters() {
  const params = new URLSearchParams();
  if (statusFilter.value) params.set('status', statusFilter.value);
  if (assigneeFilter.value) params.set('assignee', assigneeFilter.value);
  if (deadlineFilter.value) params.set('deadlineFilter', deadlineFilter.value);
  if (sortFilter.value) params.set('sort', sortFilter.value);
  const query = params.toString();
  return fetch(`/api/tasks/home${query ? `?${query}` : ''}`, { cache: 'no-store' });
}

function updateAssigneeOptions(groupedTasks, username) {
  const selectedAssignee = assigneeFilter.value;
  const assignees = new Set([username]);
  groupedTasks.forEach((group) => {
    group.tasks.forEach((task) => {
      if (task.assignee) assignees.add(task.assignee);
    });
  });

  assigneeFilter.replaceChildren(new Option('すべて', ''));
  assignees.forEach((assignee) => {
    assigneeFilter.append(new Option(assignee, assignee));
  });
  assigneeFilter.value = assignees.has(selectedAssignee) ? selectedAssignee : '';
}

function createTaskItem(task) {
  const item = document.createElement('li');
  const deadlineState = getTaskDeadlineState(task);
  if (deadlineState === 'overdue') item.classList.add('task-overdue');

  const details = document.createElement('div');
  const fields = [
    ['内容', task.content],
    ['担当者', task.assignee],
    ['状態', task.status],
    ['開始日時', task.startAt || '未設定'],
    ['終了日時', task.endAt || '未設定']
  ];

  fields.forEach(([label, value], index) => {
    if (index > 0) details.append(' / ');
    const field = document.createElement('span');
    const fieldLabel = document.createElement('strong');
    fieldLabel.textContent = `${label}: `;
    const fieldValue = document.createElement('span');
    fieldValue.textContent = value ?? '';
    if (label === '内容' && deadlineState === 'near-deadline') {
      fieldValue.classList.add('task-name-near-deadline');
    }
    field.append(fieldLabel, fieldValue);
    details.append(field);
  });

  item.append(details);
  return item;
}

function createDeadlineLabel(text, className) {
  const label = document.createElement('span');
  label.classList.add('group-deadline-label', className);
  label.textContent = text;
  return label;
}

function getTaskDeadlineState(task, now = Date.now()) {
  if (!task.endAt) return '';
  const endAt = new Date(task.endAt).getTime();
  if (!Number.isFinite(endAt)) return '';
  if (now > endAt) return 'overdue';
  if (endAt - now < DEADLINE_WARNING_WINDOW_MS) return 'near-deadline';
  return '';
}

function getTaskPriority(task, now) {
  switch (getTaskDeadlineState(task, now)) {
    case 'near-deadline':
      return 0;
    case 'overdue':
      return 1;
    default:
      return 2;
  }
}

function refreshGroups() {
  loadGroups().catch((error) => {
    groupError.textContent = error.message;
  });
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

createGroupForm.addEventListener('submit', async (event) => {
  event.preventDefault();
  groupError.textContent = '';
  const values = Object.fromEntries(new FormData(createGroupForm));

  try {
    const response = await fetch('/api/groups', {
      method: 'POST',
      headers: {
        'Content-Type': 'application/json',
        'X-CSRF-TOKEN': await getGroupCsrfToken()
      },
      body: JSON.stringify(values)
    });
    if (!response.ok) throw new Error('グループの作成に失敗しました');
    createGroupForm.reset();
    await loadGroups();
  } catch (error) {
    groupError.textContent = error.message;
  }
});

joinGroupForm.addEventListener('submit', async (event) => {
  event.preventDefault();
  groupError.textContent = '';
  const values = Object.fromEntries(new FormData(joinGroupForm));
  values.joinId = values.joinId.trim().toUpperCase();

  try {
    const response = await fetch('/api/groups/join', {
      method: 'POST',
      headers: {
        'Content-Type': 'application/json',
        'X-CSRF-TOKEN': await getGroupCsrfToken()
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
    groupError.textContent = error.message;
  }
});

[statusFilter, assigneeFilter, deadlineFilter, sortFilter].forEach((filter) => {
  filter.addEventListener('change', () => {
    loadGroups().catch((error) => {
      groupError.textContent = error.message;
    });
  });
});

if (document.visibilityState === 'visible') {
  refreshGroups();
  startHomePolling();
}
