const groupPage = document.querySelector('#group-page');
const listZone = document.querySelector('#task-list-zone');
const createZone = document.querySelector('#task-create-zone');
const taskList = document.querySelector('#task-list');
const form = document.querySelector('#task-form');
const formError = document.querySelector('#form-error');
const formTitle = document.querySelector('#task-form-title');
const submitTask = document.querySelector('#submit-task');
const assigneeInput = document.querySelector('#task-assignee');
const assigneeOptions = document.querySelector('#assignee-options');
const groupError = document.querySelector('#group-error');
const dissolveGroupButton = document.querySelector('#dissolve-group-button');
const leaveGroupButton = document.querySelector('#leave-group-button');
const groupJoinId = document.querySelector('#group-join-id');
const copyJoinIdButton = document.querySelector('#copy-join-id-button');
const copyJoinIdStatus = document.querySelector('#copy-join-id-status');
const statusFilter = document.querySelector('#filter-status');
const assigneeFilter = document.querySelector('#filter-assignee');
const deadlineFilter = document.querySelector('#filter-deadline');
const taskSort = document.querySelector('#sort-tasks');

const currentGroupId = Number(groupPage?.dataset.groupId);
const currentGroupName = groupPage?.dataset.groupName ?? '';
let editingTaskId = null;
let taskLoadSequence = 0;
let currentUserRequest = null;
let memberLoadSequence = 0;
let groupMembers = [];
let activeAssigneeOptionIndex = -1;
let isAssigneeListDismissed = false;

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

function formatTaskDateTime(task) {
  if (task.startAt === null && task.endAt === null) return '期限なし';
  const startAt = task.startAt ?? '期限なし';
  const endAt = task.endAt ?? '期限なし';
  return `${startAt} - ${endAt}`;
}

function renderTasks(tasks) {
  taskList.replaceChildren();
  tasks.forEach((task) => {
    const item = document.createElement('li');
    item.textContent = `${task.content} / 担当者: ${task.assignee} / 状態: ${task.status} / ${formatTaskDateTime(task)}`;
    const editButton = document.createElement('button');
    editButton.type = 'button';
    editButton.textContent = '編集';
    editButton.addEventListener('click', () => startEdit(task));
    item.append(' ', editButton);
    if (task.canDelete) {
      const deleteButton = document.createElement('button');
      deleteButton.type = 'button';
      deleteButton.textContent = '削除';
      deleteButton.addEventListener('click', () => deleteTask(task.id));
      item.append(' ', deleteButton);
    }
    taskList.append(item);
  });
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
  closeAssigneeOptions();
  showCreateZone();
}

function getFilteredAssigneeMembers() {
  const keyword = (assigneeInput?.value ?? '').trim().toLowerCase();
  if (!keyword) return groupMembers;
  return groupMembers.filter((member) => member.username.toLowerCase().includes(keyword));
}

function updateActiveAssigneeOption() {
  if (!assigneeOptions || !assigneeInput) return;
  const options = assigneeOptions.querySelectorAll('.assignee-option');
  options.forEach((option, index) => {
    const isActive = index === activeAssigneeOptionIndex;
    option.classList.toggle('is-active', isActive);
    option.setAttribute('aria-selected', isActive ? 'true' : 'false');
    if (isActive) {
      assigneeInput.setAttribute('aria-activedescendant', option.id);
      option.scrollIntoView({ block: 'nearest' });
    }
  });
  if (activeAssigneeOptionIndex < 0) {
    assigneeInput.removeAttribute('aria-activedescendant');
  }
}

function closeAssigneeOptions() {
  if (!assigneeOptions || !assigneeInput) return;
  assigneeOptions.hidden = true;
  assigneeOptions.replaceChildren();
  activeAssigneeOptionIndex = -1;
  assigneeInput.setAttribute('aria-expanded', 'false');
  assigneeInput.removeAttribute('aria-activedescendant');
}

function selectAssigneeOption(username) {
  if (!assigneeInput) return;
  isAssigneeListDismissed = true;
  assigneeInput.value = username;
  closeAssigneeOptions();
}

function renderAssigneeOptions() {
  if (!assigneeOptions || !assigneeInput) return;
  const candidates = getFilteredAssigneeMembers();
  if (candidates.length === 0) {
    closeAssigneeOptions();
    return;
  }

  assigneeOptions.replaceChildren();
  candidates.forEach((member, index) => {
    const option = document.createElement('li');
    option.id = `assignee-option-${index}`;
    option.className = 'assignee-option';
    option.setAttribute('role', 'option');
    option.setAttribute('aria-selected', 'false');
    option.dataset.username = member.username;
    option.textContent = member.admin ? `${member.username} (管理者)` : member.username;
    option.addEventListener('mousedown', (event) => {
      event.preventDefault();
      selectAssigneeOption(member.username);
    });
    assigneeOptions.append(option);
  });

  if (activeAssigneeOptionIndex >= candidates.length) {
    activeAssigneeOptionIndex = candidates.length - 1;
  }
  assigneeOptions.hidden = false;
  assigneeInput.setAttribute('aria-expanded', 'true');
  updateActiveAssigneeOption();
}

async function csrfToken() {
  const response = await fetch('/api/tasks/csrf');
  if (!response.ok) throw new Error('操作の準備に失敗しました');
  return (await response.json()).token;
}

async function groupCsrfToken() {
  const response = await fetch('/api/groups/csrf');
  if (!response.ok) throw new Error('操作の準備に失敗しました');
  return (await response.json()).token;
}

function fallbackCopyText(text) {
  const textArea = document.createElement('textarea');
  textArea.value = text;
  textArea.setAttribute('readonly', '');
  textArea.style.position = 'fixed';
  textArea.style.opacity = '0';
  document.body.append(textArea);
  textArea.select();
  textArea.setSelectionRange(0, textArea.value.length);
  try {
    return document.execCommand('copy');
  } finally {
    textArea.remove();
  }
}

async function copyGroupJoinId() {
  const joinId = groupJoinId?.textContent?.trim();
  copyJoinIdStatus.textContent = '';
  if (!joinId) {
    copyJoinIdStatus.textContent = '参加IDを取得できませんでした';
    return;
  }

  try {
    if (navigator.clipboard?.writeText) {
      try {
        await navigator.clipboard.writeText(joinId);
      } catch {
        if (!fallbackCopyText(joinId)) throw new Error('コピーに失敗しました');
      }
    } else if (!fallbackCopyText(joinId)) {
      throw new Error('コピーに失敗しました');
    }
    copyJoinIdStatus.textContent = '参加IDをコピーしました';
  } catch {
    copyJoinIdStatus.textContent = '参加IDをコピーできませんでした';
  }
}

async function deleteTask(id) {
  formError.textContent = '';
  try {
    const response = await fetch(`/api/tasks/${id}`, {
      method: 'DELETE',
      headers: { 'X-CSRF-TOKEN': await csrfToken() }
    });
    if (!response.ok) throw new Error(response.status === 403 ? '作成者または管理者だけが削除できます' : '削除に失敗しました');
    await loadTasks();
  } catch (error) {
    formError.textContent = error.message;
  }
}

function getCurrentUsername() {
  if (!currentUserRequest) {
    currentUserRequest = fetch('/api/tasks/current-user')
      .then((response) => {
        if (!response.ok) throw new Error('ログインユーザーを取得できませんでした');
        return response.json();
      })
      .then((user) => user.username);
  }
  return currentUserRequest;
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

function redirectForGroupAccessError(response) {
  if (response.status === 404) {
    window.location.assign('/home?notice=dissolved');
    return true;
  }
  if (response.status === 403) {
    window.location.assign('/home?error=invalid-group');
    return true;
  }
  return false;
}

async function loadTasks() {
  if (!Number.isFinite(currentGroupId)) {
    renderTasks([]);
    return;
  }
  const requestSequence = ++taskLoadSequence;
  const response = await fetch(`/api/tasks?groupId=${currentGroupId}`, { cache: 'no-store' });
  if (requestSequence !== taskLoadSequence) return;
  if (!response.ok) {
    if (redirectForGroupAccessError(response)) return;
    throw new Error('一覧を取得できませんでした');
  }
  const allTasks = await response.json();
  const username = await getCurrentUsername();
  if (requestSequence !== taskLoadSequence) return;
  updateAssigneeOptions(allTasks, username);

  const params = new URLSearchParams({ groupId: String(currentGroupId) });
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
  if (requestSequence === taskLoadSequence) {
    renderTasks(tasks);
  }
}

async function dissolveGroup() {
  if (!Number.isFinite(currentGroupId)) return;
  if (!window.confirm(`「${currentGroupName}」を解散しますか？`)) return;
  groupError.textContent = '';
  try {
    const response = await fetch(`/api/groups/${currentGroupId}`, {
      method: 'DELETE',
      headers: { 'X-CSRF-TOKEN': await groupCsrfToken() }
    });
    if (!response.ok) {
      throw new Error(response.status === 403
        ? 'グループ管理者だけが解散できます'
        : 'グループを解散できませんでした');
    }
    window.location.assign('/home');
  } catch (error) {
    groupError.textContent = error.message;
  }
}

async function leaveGroup() {
  if (!Number.isFinite(currentGroupId)) return;
  if (!window.confirm(`「${currentGroupName}」から脱退しますか？`)) return;
  groupError.textContent = '';
  try {
    const response = await fetch(`/api/groups/${currentGroupId}/members/me`, {
      method: 'DELETE',
      headers: { 'X-CSRF-TOKEN': await groupCsrfToken() }
    });
    if (!response.ok) {
      throw new Error(response.status === 400
        ? '管理者は権限譲渡またはグループ解散が必要です'
        : 'グループを脱退できませんでした');
    }
    window.location.assign('/home');
  } catch (error) {
    groupError.textContent = error.message;
  }
}

document.querySelector('#show-create').addEventListener('click', () => {
  editingTaskId = null;
  formError.textContent = '';
  form.reset();
  formTitle.textContent = 'タスク登録';
  submitTask.textContent = '登録';
  closeAssigneeOptions();
  showCreateZone();
});

document.querySelector('#cancel-create').addEventListener('click', () => {
  editingTaskId = null;
  formError.textContent = '';
  form.reset();
  formTitle.textContent = 'タスク登録';
  submitTask.textContent = '登録';
  closeAssigneeOptions();
  showListZone();
});

if (assigneeInput && assigneeOptions) {
  assigneeOptions.addEventListener('mousedown', (event) => {
    event.preventDefault();
  });

  assigneeInput.addEventListener('focus', () => {
    isAssigneeListDismissed = false;
    activeAssigneeOptionIndex = -1;
    renderAssigneeOptions();
  });

  assigneeInput.addEventListener('click', () => {
    isAssigneeListDismissed = false;
    if (assigneeOptions.hidden) {
      activeAssigneeOptionIndex = -1;
      renderAssigneeOptions();
    }
  });

  assigneeInput.addEventListener('input', () => {
    isAssigneeListDismissed = false;
    activeAssigneeOptionIndex = -1;
    renderAssigneeOptions();
  });

  assigneeInput.addEventListener('blur', () => {
    isAssigneeListDismissed = false;
    closeAssigneeOptions();
  });

  assigneeInput.addEventListener('keydown', (event) => {
    const options = assigneeOptions.querySelectorAll('.assignee-option');
    if (event.key === 'ArrowDown') {
      event.preventDefault();
      if (assigneeOptions.hidden) {
        activeAssigneeOptionIndex = -1;
        renderAssigneeOptions();
      }
      const renderedOptions = assigneeOptions.querySelectorAll('.assignee-option');
      if (renderedOptions.length > 0) {
        activeAssigneeOptionIndex = (activeAssigneeOptionIndex + 1) % renderedOptions.length;
        updateActiveAssigneeOption();
      }
      return;
    }
    if (event.key === 'ArrowUp') {
      event.preventDefault();
      if (assigneeOptions.hidden) {
        activeAssigneeOptionIndex = -1;
        renderAssigneeOptions();
      }
      const renderedOptions = assigneeOptions.querySelectorAll('.assignee-option');
      if (renderedOptions.length > 0) {
        activeAssigneeOptionIndex = activeAssigneeOptionIndex <= 0
          ? renderedOptions.length - 1
          : activeAssigneeOptionIndex - 1;
        updateActiveAssigneeOption();
      }
      return;
    }
    if (event.key === 'Enter' && !assigneeOptions.hidden && activeAssigneeOptionIndex >= 0) {
      const selectedOption = options[activeAssigneeOptionIndex];
      if (selectedOption?.dataset.username) {
        event.preventDefault();
        selectAssigneeOption(selectedOption.dataset.username);
      }
      return;
    }
    if (event.key === 'Escape' && !assigneeOptions.hidden) {
      event.preventDefault();
      isAssigneeListDismissed = true;
      closeAssigneeOptions();
    }
  });
}

form.addEventListener('submit', async (event) => {
  event.preventDefault();
  formError.textContent = '';
  const values = Object.fromEntries(new FormData(form));
  values.groupId = currentGroupId;
  values.startAt = values.startAt === '' ? null : values.startAt;
  values.endAt = values.endAt === '' ? null : values.endAt;
  try {
    const response = await fetch(editingTaskId === null ? '/api/tasks' : `/api/tasks/${editingTaskId}`, {
      method: editingTaskId === null ? 'POST' : 'PUT',
      headers: {
        'Content-Type': 'application/json',
        'X-CSRF-TOKEN': await csrfToken()
      },
      body: JSON.stringify(values)
    });
    if (!response.ok) {
      if (response.status === 400) {
        throw new Error('終了日時は開始日時以降にしてください');
      }
      throw new Error('登録に失敗しました');
    }
    form.reset();
    closeAssigneeOptions();
    editingTaskId = null;
    formTitle.textContent = 'タスク登録';
    submitTask.textContent = '登録';
    await loadTasks();
    showListZone();
  } catch (error) {
    formError.textContent = error.message;
  }
});

if (dissolveGroupButton) {
  dissolveGroupButton.addEventListener('click', dissolveGroup);
}

if (leaveGroupButton) {
  leaveGroupButton.addEventListener('click', leaveGroup);
}

if (copyJoinIdButton) {
  copyJoinIdButton.addEventListener('click', copyGroupJoinId);
}

document.querySelectorAll('#task-filters select').forEach((filter) => {
  filter.addEventListener('change', () => {
    loadTasks().catch((error) => {
      formError.textContent = error.message;
    });
  });
});

const taskStartAtInput = form.elements.startAt;
const taskEndAtInput = form.elements.endAt;
taskStartAtInput.required = false;
taskEndAtInput.required = false;

loadTasks().catch((error) => {
  formError.textContent = error.message;
});

setInterval(() => {
  if (!document.hidden) {
    loadTasks().catch((error) => {
      formError.textContent = error.message;
    });
  }
}, 3000);

async function loadMembers() {
  if (!Number.isFinite(currentGroupId)) return;
  const requestSequence = ++memberLoadSequence;
  const response = await fetch(`/api/groups/${currentGroupId}/members`, { cache: 'no-store' });
  if (requestSequence !== memberLoadSequence) return;
  if (!response.ok) {
    if (redirectForGroupAccessError(response)) return;
    throw new Error('所属メンバー一覧を取得できませんでした');
  }
  const data = await response.json();
  if (requestSequence !== memberLoadSequence) return;

  groupMembers = Array.isArray(data.members) ? data.members : [];
  if (assigneeOptions && document.activeElement === assigneeInput && !isAssigneeListDismissed) {
    renderAssigneeOptions();
  }

  const memberList = document.querySelector('#member-list');
  if (!memberList) return;
  memberList.replaceChildren();
  data.members.forEach((member) => {
    const item = document.createElement('li');
    item.textContent = member.admin ? `${member.username} (管理者)` : member.username;
    memberList.append(item);
  });
}

loadMembers().catch((error) => {
  formError.textContent = error.message;
});

setInterval(() => {
  if (!document.hidden) {
    loadMembers().catch((error) => {
      formError.textContent = error.message;
    });
  }
}, 3000);
