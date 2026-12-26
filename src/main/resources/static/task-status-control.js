const TASK_STATUSES = ['未着手', '進行中', '完了'];
const TASK_STATUS_PROPERTIES = {
  未着手: { checked: false, indeterminate: false },
  進行中: { checked: false, indeterminate: true },
  完了: { checked: true, indeterminate: false }
};

export function getNextTaskStatus(status) {
  const currentIndex = TASK_STATUSES.indexOf(status);
  if (currentIndex < 0) return null;
  return TASK_STATUSES[(currentIndex + 1) % TASK_STATUSES.length];
}

export function createTaskStatusControl(task, { canChangeStatus = false, onStatusChange } = {}) {
  const checkbox = document.createElement('input');
  checkbox.type = 'checkbox';
  checkbox.classList.add('task-status-control');
  const statusProperties = TASK_STATUS_PROPERTIES[task.status];
  checkbox.checked = statusProperties?.checked ?? false;
  checkbox.indeterminate = statusProperties?.indeterminate ?? false;
  checkbox.setAttribute('aria-label', `${task.content}の状態: ${task.status}`);

  const nextStatus = getNextTaskStatus(task.status);
  checkbox.disabled = !canChangeStatus || typeof onStatusChange !== 'function' || nextStatus === null;
  if (!checkbox.disabled) {
    checkbox.addEventListener('click', (event) => {
      event.preventDefault();
      onStatusChange(nextStatus, task);
    });
  }

  return checkbox;
}
