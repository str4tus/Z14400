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
