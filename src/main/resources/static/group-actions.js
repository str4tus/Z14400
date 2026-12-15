import { groupCsrfToken, redirectForGroupAccessError } from './task-api.js';

export function createGroupActions({ groupId, groupName, groupError, refreshMembers, reloadTasks }) {
  const roleActions = document.querySelector('#group-role-actions');

  async function dissolveGroup() {
    if (!Number.isFinite(groupId)) return;
    if (!window.confirm(`「${groupName}」を解散しますか？`)) return;
    groupError.textContent = '';
    try {
      const response = await fetch(`/api/groups/${groupId}`, {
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
    if (!Number.isFinite(groupId)) return;
    if (!window.confirm(`「${groupName}」から脱退しますか？`)) return;
    groupError.textContent = '';
    try {
      const response = await fetch(`/api/groups/${groupId}/members/me`, {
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

  async function transferAdmin() {
    if (!Number.isFinite(groupId)) return;
    const select = document.querySelector('#transfer-admin-select');
    if (!select || select.disabled || !select.value) return;

    const targetUserId = Number(select.value);
    const selectedOption = select.options[select.selectedIndex];
    const targetUsername = selectedOption?.textContent?.trim() ?? '';
    if (!Number.isFinite(targetUserId) || !targetUsername) return;
    if (!window.confirm(`「${targetUsername}」に管理者権限を譲渡しますか？`)) return;

    groupError.textContent = '';
    try {
      const response = await fetch(`/api/groups/${groupId}/admin`, {
        method: 'PUT',
        headers: {
          'Content-Type': 'application/json',
          'X-CSRF-TOKEN': await groupCsrfToken()
        },
        body: JSON.stringify({ adminUserId: targetUserId })
      });
      if (!response.ok) {
        if (redirectForGroupAccessError(response)) return;
        throw new Error(response.status === 400
          ? '有効な譲渡先メンバーを選択してください'
          : '管理者権限を譲渡できませんでした');
      }
      const roleChanged = await refreshMembers();
      if (!roleChanged) await reloadTasks();
    } catch (error) {
      groupError.textContent = error.message;
    }
  }

  function bindRoleActionHandlers() {
    const dissolveButton = document.querySelector('#dissolve-group-button');
    if (dissolveButton && dissolveButton.dataset.bound !== 'true') {
      dissolveButton.dataset.bound = 'true';
      dissolveButton.addEventListener('click', dissolveGroup);
    }

    const leaveButton = document.querySelector('#leave-group-button');
    if (leaveButton && leaveButton.dataset.bound !== 'true') {
      leaveButton.dataset.bound = 'true';
      leaveButton.addEventListener('click', leaveGroup);
    }

    const transferSelect = document.querySelector('#transfer-admin-select');
    const transferButton = document.querySelector('#transfer-admin-button');
    if (transferSelect && transferSelect.dataset.bound !== 'true') {
      transferSelect.dataset.bound = 'true';
      transferSelect.addEventListener('change', () => {
        const currentButton = document.querySelector('#transfer-admin-button');
        if (currentButton) {
          currentButton.disabled = transferSelect.disabled || !transferSelect.value;
        }
      });
    }
    if (transferButton && transferButton.dataset.bound !== 'true') {
      transferButton.dataset.bound = 'true';
      transferButton.addEventListener('click', transferAdmin);
    }
  }

  function ensureAdminControls() {
    if (!roleActions) return;
    document.querySelector('#leave-group-button')?.remove();

    let dissolveButton = document.querySelector('#dissolve-group-button');
    let controls = document.querySelector('#transfer-admin-controls');

    if (!controls) {
      controls = document.createElement('div');
      controls.id = 'transfer-admin-controls';

      const label = document.createElement('label');
      label.htmlFor = 'transfer-admin-select';
      label.textContent = '権限譲渡先';

      const select = document.createElement('select');
      select.id = 'transfer-admin-select';

      const button = document.createElement('button');
      button.id = 'transfer-admin-button';
      button.type = 'button';
      button.textContent = '管理者権限を譲渡';

      controls.append(label, ' ', select, ' ', button);
      if (dissolveButton) {
        roleActions.insertBefore(controls, dissolveButton);
      } else {
        roleActions.append(controls);
      }
    }

    if (!dissolveButton) {
      dissolveButton = document.createElement('button');
      dissolveButton.id = 'dissolve-group-button';
      dissolveButton.type = 'button';
      dissolveButton.textContent = 'グループを解散';
      roleActions.append(dissolveButton);
    }

    bindRoleActionHandlers();
  }

  function ensureLeaveButton() {
    if (!roleActions) return;
    document.querySelector('#transfer-admin-controls')?.remove();
    document.querySelector('#dissolve-group-button')?.remove();

    if (!document.querySelector('#leave-group-button')) {
      const leaveButton = document.createElement('button');
      leaveButton.id = 'leave-group-button';
      leaveButton.type = 'button';
      leaveButton.textContent = 'グループを脱退';
      roleActions.append(leaveButton);
    }

    bindRoleActionHandlers();
  }

  function syncTransferAdminControls(members, currentUserId) {
    const select = document.querySelector('#transfer-admin-select');
    const transferButton = document.querySelector('#transfer-admin-button');
    if (!select || !transferButton) return;

    const candidates = members.filter((member) => member.id !== currentUserId);
    if (candidates.length === 0) {
      const hasEmptyPlaceholder = select.options.length === 1 && select.options[0].value === '';
      if (!hasEmptyPlaceholder) {
        select.replaceChildren(new Option('譲渡可能なメンバーがいません', ''));
      }
      select.disabled = true;
      transferButton.disabled = true;
      return;
    }

    const nextOptions = candidates.map((member) => ({
      value: String(member.id),
      label: member.username
    }));
    const currentOptions = Array.from(select.options).map((option) => ({
      value: option.value,
      label: option.textContent
    }));
    const hasSameOptions = currentOptions.length === nextOptions.length
      && currentOptions.every((option, index) => (
        option.value === nextOptions[index].value && option.label === nextOptions[index].label
      ));

    if (!hasSameOptions) {
      const previousValue = select.value;
      select.replaceChildren(...nextOptions.map((option) => new Option(option.label, option.value)));
      if (nextOptions.some((option) => option.value === previousValue)) {
        select.value = previousValue;
      }
    }

    select.disabled = false;
    transferButton.disabled = !select.value;
  }

  function syncRoleActions(data) {
    const members = Array.isArray(data.members) ? data.members : [];
    if (data.canDissolve) {
      ensureAdminControls();
      syncTransferAdminControls(members, data.currentUserId);
    } else {
      ensureLeaveButton();
    }
  }

  bindRoleActionHandlers();
  return { syncRoleActions };
}
