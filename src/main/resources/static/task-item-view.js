import { createTaskStatusControl } from './task-status-control.js';

export const DEADLINE_WARNING_WINDOW_MS = 24 * 60 * 60 * 1000;

export function formatTaskDateTime(task) {
  if (task.startAt == null && task.endAt == null) return '期限なし';
  const startAt = task.startAt ?? '期限なし';
  const endAt = task.endAt ?? '期限なし';
  return `${startAt} - ${endAt}`;
}

export function getTaskDeadlineState(task, now = Date.now()) {
  if (task.status === '完了') return '';
  if (!task.endAt) return '';
  const endAt = new Date(task.endAt).getTime();
  if (!Number.isFinite(endAt)) return '';
  if (now > endAt) return 'overdue';
  if (endAt - now < DEADLINE_WARNING_WINDOW_MS) return 'near-deadline';
  return '';
}

export function getTaskPriority(task, now = Date.now()) {
  switch (getTaskDeadlineState(task, now)) {
    case 'near-deadline':
      return 0;
    case 'overdue':
      return 1;
    default:
      return 2;
  }
}

export function sortTasks(tasks, sort = '', now = Date.now()) {
  const sorted = [...tasks];
  if (!sort) {
    sorted.sort((first, second) => getTaskPriority(first, now) - getTaskPriority(second, now));
  }
  return sorted;
}

export function filterMyOpenTasks(tasks, username, onlyMyOpen = false) {
  if (!onlyMyOpen) return [...tasks];
  return tasks.filter((task) => task.assignee === username && task.status !== '完了');
}

export function createTaskListItem(
  task,
  { now = Date.now(), onEdit, onDelete, canChangeStatus = false, onStatusChange } = {}
) {
  const item = document.createElement('li');
  item.classList.add('task-item');
  const deadlineState = getTaskDeadlineState(task, now);
  if (deadlineState === 'overdue') {
    item.classList.add('task-overdue');
  }

  const nameSpan = document.createElement('span');
  nameSpan.classList.add('task-name');
  nameSpan.textContent = task.content;
  if (deadlineState === 'near-deadline') {
    nameSpan.classList.add('task-name-near-deadline');
  }

  const metaSpan = document.createElement('span');
  metaSpan.classList.add('task-meta');
  metaSpan.textContent = ` / 担当者: ${task.assignee} / 状態: `;
  metaSpan.append(
    createTaskStatusControl(task, { canChangeStatus, onStatusChange }),
    ` / ${formatTaskDateTime(task)}`
  );

  item.append(nameSpan, metaSpan);

  if (typeof onEdit === 'function') {
    const editButton = document.createElement('button');
    editButton.type = 'button';
    editButton.textContent = '編集';
    editButton.addEventListener('click', () => onEdit(task));
    item.append(' ', editButton);
  }
  if (typeof onDelete === 'function' && task.canDelete) {
    const deleteButton = document.createElement('button');
    deleteButton.type = 'button';
    deleteButton.textContent = '削除';
    deleteButton.addEventListener('click', () => onDelete(task.id));
    item.append(' ', deleteButton);
  }

  return item;
}
