package oit.is.team8.z14400;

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
class MyOpenTasksFilterTests {

  @Autowired
  private ResourceLoader resourceLoader;

  @Test
  void 両画面に本人担当未完了タスクのチェックボックスと共通絞り込みを設定する() throws IOException {
    String homeTemplate = readResource("classpath:/templates/home.html");
    String groupTemplate = readResource("classpath:/templates/group.html");
    String homeScript = readResource("classpath:/static/home.js");
    String groupScript = readResource("classpath:/static/task-list-view.js");

    assertTrue(homeTemplate.contains("id=\"home-only-my-open-filter\" type=\"checkbox\""));
    assertTrue(groupTemplate.contains("id=\"only-my-open-filter\" type=\"checkbox\""));
    assertTrue(homeTemplate.contains("自分が担当する未完了タスクのみ"));
    assertTrue(groupTemplate.contains("自分が担当する未完了タスクのみ"));
    assertTrue(homeScript.contains("filterMyOpenTasks(tasks, currentUsername, onlyMyOpenFilter.checked)"));
    assertTrue(groupScript.contains("filterMyOpenTasks(tasks, username, onlyMyOpenFilter.checked)"));
  }

  @Test
  void 本人担当絞り込みを既存の状態担当者期限条件との積集合で適用する() throws IOException {
    String homeScript = readResource("classpath:/static/home.js");
    String groupScript = readResource("classpath:/static/task-list-view.js");
    String commonScript = readResource("classpath:/static/task-item-view.js");

    assertTrue(homeScript.contains("if (statusFilter.value) filters.status = statusFilter.value;"));
    assertTrue(homeScript.contains("if (assigneeFilter.value) filters.assignee = assigneeFilter.value;"));
    assertTrue(homeScript.contains("if (deadlineFilter.value) filters.deadlineFilter = deadlineFilter.value;"));
    assertTrue(groupScript.contains("if (statusFilter.value) filters.status = statusFilter.value;"));
    assertTrue(groupScript.contains("if (assigneeFilter.value) filters.assignee = assigneeFilter.value;"));
    assertTrue(groupScript.contains("if (deadlineFilter.value) filters.deadlineFilter = deadlineFilter.value;"));
    assertTrue(commonScript.contains("task.assignee === username && task.status !== '完了'"));
    assertTrue(homeScript.contains("filterMyOpenTasks(tasks, currentUsername, onlyMyOpenFilter.checked)"));
    assertTrue(groupScript.contains("filterMyOpenTasks(tasks, username, onlyMyOpenFilter.checked)"));
  }

  @Test
  void 定期同期後もチェック状態を維持して本人担当未完了タスクだけを表示する() throws IOException {
    String homeScript = readResource("classpath:/static/home.js");
    String groupScript = readResource("classpath:/static/task-list-view.js");

    assertTrue(homeScript.contains("onlyMyOpenFilter.addEventListener('change', refreshGroups)"));
    assertTrue(groupScript.contains("onlyMyOpenFilter.addEventListener('change', refresh)"));
    assertTrue(homeScript.contains("window.setInterval(pollHomeTasks, TASK_POLL_INTERVAL_MS)"));
    assertTrue(groupScript.contains("window.setInterval(pollTasks, TASK_POLL_INTERVAL_MS)"));
    assertTrue(homeScript.contains("filterMyOpenTasks(tasks, currentUsername, onlyMyOpenFilter.checked)"));
    assertTrue(groupScript.contains("filterMyOpenTasks(tasks, username, onlyMyOpenFilter.checked)"));
  }

  private String readResource(String location) throws IOException {
    Resource resource = resourceLoader.getResource(location);
    try (InputStream input = resource.getInputStream()) {
      return new String(input.readAllBytes(), StandardCharsets.UTF_8);
    }
  }
}
