import { initializeGroupCopy } from './group-copy.js';
import { createGroupActions } from './group-actions.js';
import { startMemberSync } from './member-sync.js';
import { initializeTaskForm } from './task-form.js';
import { createTaskListView } from './task-list-view.js';

const groupPage = document.querySelector('#group-page');
const groupError = document.querySelector('#group-error');

const currentGroupId = Number(groupPage?.dataset.groupId);
const currentGroupName = groupPage?.dataset.groupName ?? '';
let formActions = {
  startEdit: () => { },
  deleteTask: () => { }
};
const taskListView = createTaskListView({
  groupId: currentGroupId,
  onEdit: (task) => formActions.startEdit(task),
  onDelete: (taskId) => formActions.deleteTask(taskId)
});
formActions = initializeTaskForm({
  groupId: currentGroupId,
  loadTasks: taskListView.loadTasks
});

let refreshMembers = () => Promise.resolve(false);
const groupActions = createGroupActions({
  groupId: currentGroupId,
  groupName: currentGroupName,
  groupError,
  refreshMembers: () => refreshMembers(),
  reloadTasks: taskListView.loadTasks
});
refreshMembers = startMemberSync({
  groupId: currentGroupId,
  memberList: document.querySelector('#member-list'),
  combobox: formActions.assigneeCombobox,
  syncRoleActions: groupActions.syncRoleActions,
  reloadTasks: taskListView.loadTasks,
  errorElement: document.querySelector('#form-error')
});
initializeGroupCopy();

taskListView.initialize();
