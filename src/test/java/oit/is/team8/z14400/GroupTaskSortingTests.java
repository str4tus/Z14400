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
class GroupTaskSortingTests {

  @Autowired
  private ResourceLoader resourceLoader;

  @Test
  void グループ画面に無し登録順昇順降順の選択肢を追加する() throws IOException {
    String template = readResource("classpath:/templates/group.html");

    int noneIndex = template.indexOf("<option value=\"\">無し</option>");
    int orderIndex = template.indexOf("<option value=\"order\">登録順</option>");
    int ascIndex = template.indexOf("<option value=\"endAtAsc\">期限が近い順（昇順）</option>");
    int descIndex = template.indexOf("<option value=\"endAtDesc\">期限が遠い順（降順）</option>");

    assertTrue(noneIndex >= 0);
    assertTrue(orderIndex > noneIndex);
    assertTrue(ascIndex > orderIndex);
    assertTrue(descIndex > ascIndex);
  }

  @Test
  void 無しは共通期限優先ソートを適用し登録順と期限順には重ねない() throws IOException {
    String sharedScript = readResource("classpath:/static/task-item-view.js");
    String viewScript = readResource("classpath:/static/task-list-view.js");

    assertTrue(sharedScript.contains("export function sortTasks(tasks, sort = '', now = Date.now())"));
    assertTrue(sharedScript.contains("getTaskPriority(first, now) - getTaskPriority(second, now)"));
    assertTrue(viewScript.contains("import { sortTasks } from './task-item-view.js'"));
    assertTrue(viewScript.contains("taskSort.value === '' ? sortTasks(filteredTasks, '', now) : filteredTasks"));
    assertTrue(viewScript.contains("if (taskSort.value !== 'order') filters.sort = taskSort.value"));
  }

  @Test
  void 定期同期とフィルター変更後も並び替え選択を維持する() throws IOException {
    String viewScript = readResource("classpath:/static/task-list-view.js");

    assertTrue(viewScript.contains("document.querySelectorAll('#task-filters select').forEach"));
    assertTrue(viewScript.contains("filter.addEventListener('change', refresh)"));
    assertTrue(viewScript.contains("window.setInterval(pollTasks, TASK_POLL_INTERVAL_MS)"));
  }

  private String readResource(String location) throws IOException {
    Resource resource = resourceLoader.getResource(location);
    try (InputStream input = resource.getInputStream()) {
      return new String(input.readAllBytes(), StandardCharsets.UTF_8);
    }
  }
}
