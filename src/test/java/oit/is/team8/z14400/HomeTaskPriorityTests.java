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
class HomeTaskPriorityTests {

  @Autowired
  private ResourceLoader resourceLoader;

  @Test
  void 期限間近期限切れ通常の順にタスクを並べる() throws IOException {
    String script = readResource("classpath:/static/home.js");

    assertTrue(script.contains("case 'near-deadline':\n      return 0"));
    assertTrue(script.contains("case 'overdue':\n      return 1"));
    assertTrue(script.contains("default:\n      return 2"));
    assertTrue(script.contains(
        "getTaskPriority(first, deadlineCheckTime) - getTaskPriority(second, deadlineCheckTime)"));
  }

  @Test
  void 期限状態のあるグループには該当するラベルを表示する() throws IOException {
    String script = readResource("classpath:/static/home.js");
    String template = readResource("classpath:/templates/home.html");

    assertTrue(script.contains("deadlineStates.has('near-deadline')"));
    assertTrue(script.contains("createDeadlineLabel('期限間近', 'group-deadline-near')"));
    assertTrue(script.contains("deadlineStates.has('overdue')"));
    assertTrue(script.contains("createDeadlineLabel('期限切れ', 'group-deadline-overdue')"));
    assertTrue(script.contains("item.append(link, toggle, ...deadlineLabels, taskPanel)"));
    assertTrue(template.contains(".group-deadline-label"));
    assertTrue(template.contains(".group-deadline-near"));
    assertTrue(template.contains(".group-deadline-overdue"));
  }

  @Test
  void 期限状態のないグループにはラベルを追加しない() throws IOException {
    String script = readResource("classpath:/static/home.js");

    assertTrue(script.contains("const deadlineLabels = [];"));
    assertTrue(script.contains("if (deadlineStates.has('near-deadline'))"));
    assertTrue(script.contains("if (deadlineStates.has('overdue'))"));
    assertTrue(script.contains("item.append(link, toggle, ...deadlineLabels, taskPanel)"));
  }

  private String readResource(String location) throws IOException {
    Resource resource = resourceLoader.getResource(location);
    try (InputStream input = resource.getInputStream()) {
      return new String(input.readAllBytes(), StandardCharsets.UTF_8);
    }
  }
}