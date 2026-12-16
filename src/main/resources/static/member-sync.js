import { redirectForGroupAccessError } from './task-api.js';

const MEMBER_SYNC_INTERVAL_MS = 3000;

export function startMemberSync({ groupId, memberList, combobox, syncRoleActions, reloadTasks, errorElement }) {
  let requestSequence = 0;
  let currentCanDissolve = null;
  let pollTimer = null;

  async function refreshMembers() {
    if (!Number.isFinite(groupId)) return false;
    const sequence = ++requestSequence;
    const response = await fetch(`/api/groups/${groupId}/members`, { cache: 'no-store' });
    if (sequence !== requestSequence) return false;
    if (!response.ok) {
      if (redirectForGroupAccessError(response)) return false;
      throw new Error('所属メンバー一覧を取得できませんでした');
    }

    const data = await response.json();
    if (sequence !== requestSequence) return false;

    const members = Array.isArray(data.members) ? data.members : [];
    combobox.setMembers(members);

    const nextCanDissolve = Boolean(data.canDissolve);
    const roleChanged = currentCanDissolve !== null && currentCanDissolve !== nextCanDissolve;
    currentCanDissolve = nextCanDissolve;
    syncRoleActions(data);

    if (memberList) {
      memberList.replaceChildren();
      members.forEach((member) => {
        const item = document.createElement('li');
        item.textContent = member.admin ? `${member.username} (管理者)` : member.username;
        memberList.append(item);
      });
    }

    if (roleChanged) await reloadTasks();
    return roleChanged;
  }

  function refreshWithErrorHandling() {
    refreshMembers().catch((error) => {
      errorElement.textContent = error.message;
    });
  }

  function stopPolling() {
    if (pollTimer === null) return;
    window.clearInterval(pollTimer);
    pollTimer = null;
  }

  function startPolling() {
    if (pollTimer !== null || document.visibilityState !== 'visible') return;
    pollTimer = window.setInterval(() => {
      if (document.visibilityState === 'visible') refreshWithErrorHandling();
    }, MEMBER_SYNC_INTERVAL_MS);
  }

  document.addEventListener('visibilitychange', () => {
    if (document.visibilityState === 'visible') {
      refreshWithErrorHandling();
      startPolling();
    } else {
      stopPolling();
    }
  });
  window.addEventListener('pagehide', stopPolling);
  window.addEventListener('pageshow', startPolling);

  if (document.visibilityState === 'visible') {
    refreshWithErrorHandling();
    startPolling();
  }

  return refreshMembers;
}
