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
  const [groupsResponse, tasksResponse] = await Promise.all([
    fetch('/api/groups', { cache: 'no-store' }),
    fetch('/api/tasks/home', { cache: 'no-store' })
  ]);
  if (!groupsResponse.ok) throw new Error('グループ一覧を取得できませんでした');
  if (!tasksResponse.ok) throw new Error('タスク一覧を取得できませんでした');

  const groups = await groupsResponse.json();
  const groupedTasks = await tasksResponse.json();
  const tasksByGroupId = new Map(
    groupedTasks.map((entry) => [String(entry.groupId), entry.tasks])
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

    const taskPanel = document.createElement('div');
    taskPanel.id = taskPanelId;
    taskPanel.hidden = true;
    const tasks = tasksByGroupId.get(String(group.id)) || [];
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
    });

    item.append(link, toggle, taskPanel);
    groupList.append(item);
  });
}

function createTaskItem(task) {
  const item = document.createElement('li');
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
    field.append(fieldLabel, document.createTextNode(value ?? ''));
    details.append(field);
  });

  item.append(details);
  return item;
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
