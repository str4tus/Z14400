const groupPage = document.querySelector('#group-page');
const disclosure = document.querySelector('#group-activity-log-disclosure');
const statusElement = document.querySelector('#group-activity-log-status');
const logList = document.querySelector('#group-activity-log-list');

const actionLabels = {
  CREATE: '作成',
  UPDATE: '更新',
  DELETE: '削除',
  JOIN: '参加',
  LEAVE: '脱退',
  TRANSFER_ADMIN: '管理者権限の譲渡',
  DISSOLVE: '解散'
};
const targetLabels = {
  TASK: 'タスク',
  USER: 'メンバー',
  GROUP: 'グループ'
};
const detailLabels = {
  content: 'タスク内容',
  assignee: '担当者',
  status: '状態',
  startAt: '開始日時',
  endAt: '終了日時',
  oldAdminUserId: '変更前の管理者ID',
  newAdminUserId: '変更後の管理者ID',
  field: '変更項目'
};

function appendDefinition(list, label, value) {
  const term = document.createElement('dt');
  term.textContent = label;
  const description = document.createElement('dd');
  description.textContent = value == null || value === '' ? '（記録なし）' : String(value);
  list.append(term, description);
}

function appendDetails(container, detailsJson) {
  if (!detailsJson) return;

  let details;
  try {
    details = JSON.parse(detailsJson);
  } catch {
    const text = document.createElement('p');
    text.textContent = detailsJson;
    container.append(text);
    return;
  }

  if (details && typeof details === 'object' && !Array.isArray(details)) {
    const list = document.createElement('dl');
    list.className = 'activity-log-detail-values';
    Object.entries(details).forEach(([key, value]) => {
      appendDefinition(list, detailLabels[key] ?? key, value);
    });
    container.append(list);
  } else {
    const text = document.createElement('p');
    text.textContent = String(details);
    container.append(text);
  }
}

function renderLog(log) {
  const item = document.createElement('li');
  item.className = 'activity-log-item';
  const targetType = targetLabels[log.targetType] ?? log.targetType ?? '対象';
  const operatedAt = log.operatedAt == null ? '' : String(log.operatedAt).replace('T', ' ');

  const summary = document.createElement('div');
  summary.className = 'activity-log-summary';

  const time = document.createElement('time');
  time.className = 'activity-log-time';
  time.dateTime = log.operatedAt ?? '';
  time.textContent = operatedAt || '日時不明';

  const action = document.createElement('span');
  action.className = 'activity-log-action';
  action.textContent = actionLabels[log.actionType] ?? log.actionType ?? '操作';

  const target = document.createElement('span');
  target.className = 'activity-log-target';
  target.textContent = `${targetType}「${log.targetDisplayName ?? ''}」`;

  const operator = document.createElement('span');
  operator.className = 'activity-log-operator';
  operator.textContent = `操作者: ${log.operatorName ?? '記録なし'}`;

  summary.append(time, action, target, operator);

  const details = document.createElement('details');
  details.className = 'activity-log-details';
  const detailsSummary = document.createElement('summary');
  detailsSummary.textContent = '変更内容を見る';

  const changes = document.createElement('dl');
  changes.className = 'activity-log-detail-values';
  appendDefinition(changes, '変更前', log.beforeValue);
  appendDefinition(changes, '変更後', log.afterValue);

  details.append(detailsSummary, changes);
  appendDetails(details, log.detailsJson);
  item.append(summary, details);
  return item;
}

async function loadLogs() {
  if (!groupPage || !disclosure || !statusElement || !logList) return;
  statusElement.textContent = '操作ログを読み込んでいます。';

  try {
    const groupId = encodeURIComponent(groupPage.dataset.groupId);
    const response = await fetch(`/api/groups/${groupId}/activity-logs`, {
      headers: { Accept: 'application/json' }
    });
    if (!response.ok) {
      statusElement.textContent = response.status === 403
        ? '操作ログを閲覧する権限がありません。'
        : '操作ログを取得できませんでした。';
      return;
    }

    const logs = await response.json();
    if (!Array.isArray(logs) || logs.length === 0) {
      statusElement.textContent = '直近30日の操作ログはありません。';
      return;
    }

    logList.replaceChildren(...logs.map(renderLog));
    statusElement.textContent = `${logs.length}件の操作ログを表示しています。`;
  } catch {
    statusElement.textContent = '操作ログを取得できませんでした。通信状態を確認してください。';
  }
}

if (disclosure) {
  let loaded = false;
  disclosure.addEventListener('toggle', () => {
    if (disclosure.open && !loaded) {
      loaded = true;
      loadLogs();
    }
  });
}
