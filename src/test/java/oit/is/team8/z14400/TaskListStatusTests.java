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
  void グループ画面は担当者本人だけ操作可能にし成功時に再取得する() throws IOException {
    String script = readResource("classpath:/static/task-list-view.js");

    assertTrue(script.contains("task.assignee === username"));
    assertTrue(script.contains("await updateTaskStatus(task.id, nextStatus)"));
    assertTrue(script.contains("formError.textContent = ''"));
    assertTrue(script.contains("refresh()"));
  }

  @Test
  void ホーム画面は担当者判定とサマリー再同期を設定する() throws IOException {
    String script = readResource("classpath:/static/home.js");

    assertTrue(script.contains("task.assignee === currentUsername"));
    assertThat(script).containsSubsequence(
        "await updateTaskStatus(task.id, nextStatus)",
        "refreshGroups();",
        "function refreshGroups()",
        "loadGroups().catch(handleLoadError)");
  }

  @Test
  void API失敗時はエラー通知とサーバー状態への再同期を行う() throws IOException {
    String groupScript = readResource("classpath:/static/task-list-view.js");
    String homeScript = readResource("classpath:/static/home.js");

    assertTrue(groupScript.contains("formError.textContent = error.message"));
    assertTrue(groupScript.contains("refresh()"));
    assertThat(homeScript).containsSubsequence(
        "await updateTaskStatus(task.id, nextStatus)",
        "catch (error)",
        "updateErrorMessages({ taskStatus: error.message })",
        "await loadGroups({ allowResync: false }).catch(handleLoadError)");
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
        .containsOnlyOnce("updateErrorMessages({ taskStatus: '' })")
        .containsSubsequence(
            "await updateTaskStatus(task.id, nextStatus)",
            "updateErrorMessages({ taskStatus: error.message })",
            "return;",
            "updateErrorMessages({ taskStatus: '' })",
            "refreshGroups()");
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
