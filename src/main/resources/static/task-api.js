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
