let currentUserRequest = null;

export async function csrfToken() {
  const response = await fetch('/api/tasks/csrf');
  if (!response.ok) throw new Error('操作の準備に失敗しました');
  return (await response.json()).token;
}

export async function groupCsrfToken() {
  const response = await fetch('/api/groups/csrf');
  if (!response.ok) throw new Error('操作の準備に失敗しました');
  return (await response.json()).token;
}

export function getCurrentUsername() {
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

export function redirectForGroupAccessError(response) {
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

export async function fetchTasks(groupIds, filters = {}) {
  const ids = Array.isArray(groupIds) ? groupIds : [groupIds];
  const normalizedIds = ids.filter((id) => id !== null && id !== undefined && id !== '' && Number.isFinite(Number(id)));
  if (normalizedIds.length === 0) return [];

  const params = new URLSearchParams();
  normalizedIds.forEach((id) => params.append('groupId', String(id)));
  if (filters.status) params.set('status', filters.status);
  if (filters.assignee) params.set('assignee', filters.assignee);
  if (filters.deadlineFilter) params.set('deadlineFilter', filters.deadlineFilter);
  if (filters.sort && filters.sort !== 'order') params.set('sort', filters.sort);

  const response = await fetch(`/api/tasks?${params}`, { cache: 'no-store' });
  if (!response.ok) {
    const error = new Error('一覧を取得できませんでした');
    error.response = response;
    throw error;
  }
  return response.json();
}

export async function fetchAssignees() {
  const response = await fetch('/api/tasks/assignees', { cache: 'no-store' });
  if (!response.ok) {
    const error = new Error('担当者一覧を取得できませんでした');
    error.response = response;
    throw error;
  }
  return response.json();
}

export async function updateTaskStatus(taskId, status) {
  const response = await fetch(`/api/tasks/${encodeURIComponent(taskId)}/status`, {
    method: 'PATCH',
    headers: {
      'Content-Type': 'application/json',
      'X-CSRF-TOKEN': await csrfToken()
    },
    body: JSON.stringify({ status })
  });
  if (!response.ok) {
    if (response.status === 403) throw new Error('担当者本人だけが状態を変更できます');
    if (response.status === 400) throw new Error('不正なタスク状態です');
    if (response.status === 404) throw new Error('タスクが見つかりませんでした');
    throw new Error('タスクの状態変更に失敗しました');
  }
  return response.json();
}

// 行が定期同期で作り直されても、更新と再取得が終わるまで同じタスクの再送を防ぐ。
export function createTaskStatusHandler(onResult) {
  const pendingTaskIds = new Set();
  return (nextStatus, task) => {
    if (pendingTaskIds.has(task.id)) return;
    pendingTaskIds.add(task.id);
    return updateTaskStatus(task.id, nextStatus)
      .then(() => onResult(null), (error) => onResult(error))
      .finally(() => pendingTaskIds.delete(task.id));
  };
}
