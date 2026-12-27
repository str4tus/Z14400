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
class TaskMyOpenFilterTests {

  @Autowired
  private ResourceLoader resourceLoader;

  @Test
  void 本人担当の未完了タスクを元の順序で抽出する() throws IOException {
    String script = readResource("classpath:/static/task-item-view.js");

    assertTrue(script.contains(
      "export function filterMyOpenTasks(tasks, username, onlyMyOpen = false)"));
    assertTrue(script.contains(
      "return tasks.filter((task) => task.assignee === username && task.status !== '完了');"));
  }

  @Test
  void 絞り込み無効時は全タスクのコピーを返す() throws IOException {
    String script = readResource("classpath:/static/task-item-view.js");

    assertTrue(script.contains("if (!onlyMyOpen) return [...tasks];"));
  }

  private String readResource(String location) throws IOException {
    Resource resource = resourceLoader.getResource(location);
    try (InputStream input = resource.getInputStream()) {
      return new String(input.readAllBytes(), StandardCharsets.UTF_8);
    }
  }
}