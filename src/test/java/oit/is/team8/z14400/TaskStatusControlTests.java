package oit.is.team8.z14400;

import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.core.io.Resource;
import org.springframework.core.io.ResourceLoader;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest
@AutoConfigureMockMvc
class TaskStatusControlTests {

  @Autowired
  private MockMvc mockMvc;

  @Autowired
  private ResourceLoader resourceLoader;

  @Test
  void チェックボックスのcheckedとindeterminateで3状態を表す() throws IOException {
    String script = readResource("classpath:/static/task-status-control.js");

    assertTrue(script.contains("const TASK_STATUSES = ['未着手', '進行中', '完了']"));
    assertTrue(script.contains("未着手: { checked: false, indeterminate: false }"));
    assertTrue(script.contains("進行中: { checked: false, indeterminate: true }"));
    assertTrue(script.contains("完了: { checked: true, indeterminate: false }"));
    assertTrue(script.contains("document.createElement('input')"));
    assertTrue(script.contains("checkbox.type = 'checkbox'"));
    assertTrue(script.contains("checkbox.checked = statusProperties?.checked ?? false"));
    assertTrue(script.contains("checkbox.indeterminate = statusProperties?.indeterminate ?? false"));
    assertTrue(script.contains("return TASK_STATUSES[(currentIndex + 1) % TASK_STATUSES.length]"));
  }

  @Test
  void クリックは標準切替を抑止し次状態をコールバックへ渡す() throws IOException {
    String script = readResource("classpath:/static/task-status-control.js");

    assertTrue(script.contains("const nextStatus = getNextTaskStatus(task.status)"));
    assertTrue(script.contains("checkbox.addEventListener('click', (event) => {\n      event.preventDefault();\n      onStatusChange(nextStatus, task);"));
  }

  @Test
  void 操作不可または状態不明のときコントロールを無効にする() throws IOException {
    String script = readResource("classpath:/static/task-status-control.js");

    assertTrue(script.contains(
      "checkbox.disabled = !canChangeStatus || typeof onStatusChange !== 'function' || nextStatus === null"));
    assertTrue(script.contains("if (!checkbox.disabled)"));
    assertTrue(script.contains("checkbox.setAttribute('aria-label', `${task.content}の状態: ${task.status}`)"));
  }

  @Test
  void 共通タスク行が状態コントロールを描画し操作設定を渡す() throws Exception {
    String script = readResource("classpath:/static/task-item-view.js");

    assertTrue(script.contains("import { createTaskStatusControl } from './task-status-control.js'"));
    assertTrue(script.contains("canChangeStatus = false, onStatusChange"));
    assertTrue(script.contains("createTaskStatusControl(task, { canChangeStatus, onStatusChange })"));

    mockMvc.perform(get("/task-status-control.js").with(user("status-control-user")))
        .andExpect(status().isOk())
        .andExpect(content().string(org.hamcrest.Matchers.containsString("export function createTaskStatusControl")));
  }

  private String readResource(String location) throws IOException {
    Resource resource = resourceLoader.getResource(location);
    try (InputStream input = resource.getInputStream()) {
      return new String(input.readAllBytes(), StandardCharsets.UTF_8);
    }
  }
}
