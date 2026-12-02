const groupList = document.querySelector('#group-list');
const groupError = document.querySelector('#group-error');
const createGroupForm = document.querySelector('#create-group-form');
const joinGroupForm = document.querySelector('#join-group-form');

async function getGroupCsrfToken() {
  const response = await fetch('/api/groups/csrf');
  if (!response.ok) throw new Error('操作の準備に失敗しました');
  return (await response.json()).token;
}

async function loadGroups() {
  const response = await fetch('/api/groups', { cache: 'no-store' });
  if (!response.ok) throw new Error('グループ一覧を取得できませんでした');

  const groups = await response.json();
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
    item.append(link);
    groupList.append(item);
  });
}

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
      throw new Error(response.status === 404 ? '参加IDが無効です' : 'グループへの参加に失敗しました');
    }
    joinGroupForm.reset();
    await loadGroups();
  } catch (error) {
    groupError.textContent = error.message;
  }
});

loadGroups().catch((error) => {
  groupError.textContent = error.message;
});