const TASK_STATUSES = ['未着手', '進行中', '完了'];
const TASK_STATUS_SYMBOLS = {
  未着手: '',
  進行中: '-',
  完了: '☑'
};

export function getNextTaskStatus(status) {
  const currentIndex = TASK_STATUSES.indexOf(status);
  if (currentIndex < 0) return null;
  return TASK_STATUSES[(currentIndex + 1) % TASK_STATUSES.length];
}

export function createTaskStatusControl(task, { canChangeStatus = false, onStatusChange } = {}) {
  const button = document.createElement('button');
  button.type = 'button';
  button.classList.add('task-status-control');
  button.textContent = TASK_STATUS_SYMBOLS[task.status] ?? '';
  button.setAttribute('aria-label', `状態: ${task.status}`);

  const nextStatus = getNextTaskStatus(task.status);
  button.disabled = !canChangeStatus || typeof onStatusChange !== 'function' || nextStatus === null;
  if (!button.disabled) {
    button.addEventListener('click', () => onStatusChange(nextStatus, task));
  }

  return button;
}
