package oit.is.team8.z14400;

import static org.assertj.core.api.Assertions.assertThat;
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
class TaskListStatusTests {

  @Autowired
  private ResourceLoader resourceLoader;

  @Test
  void 共通タスクAPIが状態更新をPATCHで呼び出す() throws IOException {
    String script = readResource("classpath:/static/task-api.js");

    assertTrue(script.contains("export async function updateTaskStatus(taskId, status)"));
    assertTrue(script.contains("method: 'PATCH'"));
    assertTrue(script.contains("/api/tasks/${encodeURIComponent(taskId)}/status"));
    assertTrue(script.contains("body: JSON.stringify({ status })"));
  }

  @Test
  void 両画面は担当者の行だけ共通部品に状態変更処理を渡す() throws IOException {
    String group = readResource("classpath:/static/task-list-view.js");
    String home = readResource("classpath:/static/home.js");

    assertThat(group).containsSubsequence("task.assignee === username",
        "canChangeStatus: true, onStatusChange", ": createTaskListItem(task, { now, onEdit, onDelete })");
    assertThat(home).containsSubsequence("task.assignee === currentUsername",
        "canChangeStatus: true, onStatusChange", ": createTaskListItem(task, { now: deadlineCheckTime })");
    for (String script : new String[] { group, home }) {
      assertThat(script).contains("const onStatusChange = createTaskStatusHandler(")
          .doesNotContain("querySelector('.task-status-control')", "getNextTaskStatus(");
    }
  }

  @Test
  void 状態変更中は同じタスクの二重送信を防ぎ再取得後に再操作できる() throws IOException {
    String script = readResource("classpath:/static/task-api.js");

    assertThat(script).containsSubsequence(
        "const pendingTaskIds = new Set()",
        "return (nextStatus, task) =>",
        "if (pendingTaskIds.has(task.id)) return",
        "pendingTaskIds.add(task.id)",
        "updateTaskStatus(task.id, nextStatus)",
        ".then(() => onResult(null), (error) => onResult(error))",
        ".finally(() => pendingTaskIds.delete(task.id))");
  }

  @Test
  void 状態変更の成否に応じてエラーを表示または解除し両画面の一覧とサマリーを再取得する() throws IOException {
    String groupScript = readResource("classpath:/static/task-list-view.js");
    String homeScript = readResource("classpath:/static/home.js");

    assertThat(groupScript).containsSubsequence(
        "createTaskStatusHandler((error) =>",
        "formError.textContent = error?.message ?? ''",
        "return refresh()",
        "return loadTasks().catch(");
    assertThat(homeScript).containsSubsequence(
        "createTaskStatusHandler((error) =>",
        "updateErrorMessages({ taskStatus: error?.message ?? '' })",
        "return loadGroups({ allowResync: !error }).catch(handleLoadError)");
  }

  @Test
  void ホーム画面の再取得と定期同期は一覧の取得エラーだけを消す() throws IOException {
    String homeScript = readResource("classpath:/static/home.js");

    assertThat(homeScript)
        .contains("Object.assign(errorMessages, changes)")
        .contains("updateErrorMessages({ load: error.message })")
        .contains("updateErrorMessages({ load: '' })")
        .containsOnlyOnce("groupError.textContent = ")
        .doesNotContain("groupError.textContent = ''");
  }

  @Test
  void ホーム画面の状態変更エラーは次の状態変更が成功したときだけ消す() throws IOException {
    String homeScript = readResource("classpath:/static/home.js");

    assertThat(homeScript)
        .containsOnlyOnce("updateErrorMessages({ taskStatus:")
        .contains("updateErrorMessages({ taskStatus: error?.message ?? '' })")
        .doesNotContain("updateErrorMessages({ taskStatus: '' })");
  }

  @Test
  void 他者担当のチェックボックスは無効になる設定を共通部品で提供する() throws IOException {
    String itemScript = readResource("classpath:/static/task-item-view.js");
    String controlScript = readResource("classpath:/static/task-status-control.js");

    assertTrue(itemScript.contains("canChangeStatus = false, onStatusChange"));
    assertTrue(controlScript.contains("checkbox.disabled = !canChangeStatus || typeof onStatusChange !== 'function' || nextStatus === null"));
  }

  private String readResource(String location) throws IOException {
    Resource resource = resourceLoader.getResource(location);
    try (InputStream input = resource.getInputStream()) {
      return new String(input.readAllBytes(), StandardCharsets.UTF_8);
    }
  }
}
