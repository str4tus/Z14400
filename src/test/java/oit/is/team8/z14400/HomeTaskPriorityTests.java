package oit.is.team8.z14400;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.core.io.Resource;
import org.springframework.core.io.ResourceLoader;

@SpringBootTest
class HomeTaskPriorityTests {

  @Autowired
  private ResourceLoader resourceLoader;

  @Test
  void 期限間近期限切れ通常の順にタスクを並べる() throws IOException {
    String script = readResource("classpath:/static/home.js");

    assertTrue(script.contains("import { createTaskListItem, getTaskDeadlineState } from './task-item-view.js'"));
    assertTrue(script.contains("case 'near-deadline':\n      return 0"));
    assertTrue(script.contains("case 'overdue':\n      return 1"));
    assertTrue(script.contains("default:\n      return 2"));
    assertTrue(script.contains(
        "getTaskPriority(first, deadlineCheckTime) - getTaskPriority(second, deadlineCheckTime)"));
  }

  @Test
  void 各グループにタスク件数を常時表示し期限状態がある件数だけラベルを表示する() throws IOException {
    String script = readResource("classpath:/static/home.js");
    String template = readResource("classpath:/templates/home.html");

    assertTrue(script.contains("countLabel.textContent = `タスク: ${group.taskCount ?? 0}件`"));
    assertTrue(script.contains("if (group.nearDeadlineCount > 0)"));
    assertTrue(script.contains(
        "createDeadlineLabel(`期限間近: ${group.nearDeadlineCount}件`, 'group-deadline-near')"));
    assertTrue(script.contains("if (group.overdueCount > 0)"));
    assertTrue(script.contains(
        "createDeadlineLabel(`期限切れ: ${group.overdueCount}件`, 'group-deadline-overdue')"));
    assertTrue(template.contains(".group-task-count"));
    assertTrue(template.contains(".group-deadline-label"));
    assertTrue(template.contains(".group-deadline-near"));
    assertTrue(template.contains(".group-deadline-overdue"));
  }

  @Test
  void グループ枠を再生成せず部分更新し展開中グループのタスクリストだけを更新する() throws IOException {
    String script = readResource("classpath:/static/home.js");

    assertTrue(script.contains("const groupRows = new Map()"));
    assertTrue(script.contains("function syncGroupList(groups)"));
    assertTrue(script.contains("function updateGroupSummary(summaryContainer, group)"));
    assertTrue(script.contains("function renderExpandedGroupTasks(tasks)"));
    assertTrue(script.contains("taskList.classList.add('task-list')"));
    assertTrue(script.contains("createTaskListItem(task, { now: deadlineCheckTime })"));
    assertFalse(script.contains("onEdit"));
    assertFalse(script.contains("onDelete"));
    assertFalse(script.contains("groupList.replaceChildren();"));
  }

  private String readResource(String location) throws IOException {
    Resource resource = resourceLoader.getResource(location);
    try (InputStream input = resource.getInputStream()) {
      return new String(input.readAllBytes(), StandardCharsets.UTF_8);
    }
  }
}
