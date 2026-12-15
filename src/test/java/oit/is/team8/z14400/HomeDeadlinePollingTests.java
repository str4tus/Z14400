package oit.is.team8.z14400;

import static org.hamcrest.Matchers.hasSize;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.core.io.Resource;
import org.springframework.core.io.ResourceLoader;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.transaction.annotation.Transactional;

import oit.is.team8.z14400.model.Group;
import oit.is.team8.z14400.model.GroupMapper;
import oit.is.team8.z14400.model.Task;
import oit.is.team8.z14400.model.TaskMapper;
import oit.is.team8.z14400.model.User;
import oit.is.team8.z14400.model.UserMapper;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class HomeDeadlinePollingTests {

  @Autowired
  private MockMvc mockMvc;

  @Autowired
  private GroupMapper groupMapper;

  @Autowired
  private TaskMapper taskMapper;

  @Autowired
  private UserMapper userMapper;

  @Autowired
  private ResourceLoader resourceLoader;

  @Test
  void 別利用者が削除したタスクは次のホーム一覧取得で表示されない() throws Exception {
    Group group = createGroup("home-task-owner", "home-task-viewer");
    Task task = new Task();
    task.setGroupId(group.getId());
    task.setCreator("home-task-owner");
    task.setContent("削除同期テスト");
    task.setAssignee("home-task-owner");
    task.setStatus("未着手");
    taskMapper.insert(task);

    mockMvc.perform(get("/api/tasks/home").with(user("home-task-viewer")))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$[0].tasks", hasSize(1)));

    mockMvc.perform(delete("/api/tasks/" + task.getId())
        .with(user("home-task-owner"))
        .with(csrf()))
        .andExpect(status().isNoContent());

    mockMvc.perform(get("/api/tasks/home").with(user("home-task-viewer")))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$[0].tasks", hasSize(0)));
  }

  @Test
  void 期限間近は24時間未満のタスク名だけを強調する() throws IOException {
    String script = readResource("classpath:/static/home.js");
    String template = readResource("classpath:/templates/home.html");

    assertTrue(script.contains("endAt - now < DEADLINE_WARNING_WINDOW_MS"));
    assertTrue(script.contains("fieldValue.classList.add('task-name-near-deadline')"));
    assertTrue(template.contains(".task-name-near-deadline"));
    assertTrue(template.contains("color: #c00"));
  }

  @Test
  void 期限切れタスクは行全体をグレーアウトし一覧から除外しない() throws IOException {
    String script = readResource("classpath:/static/home.js");
    String template = readResource("classpath:/templates/home.html");

    assertTrue(script.contains("if (now > endAt) return 'overdue'"));
    assertTrue(script.contains("item.classList.add('task-overdue')"));
    assertTrue(template.contains(".task-overdue"));
    assertTrue(template.contains("background-color: #eee"));
  }

  @Test
  void ホームが表示中だけ3秒間隔で同期し非表示時にタイマーを停止する() throws IOException {
    String script = readResource("classpath:/static/home.js");

    assertTrue(script.contains("const TASK_POLL_INTERVAL_MS = 3000"));
    assertTrue(script.contains("document.visibilityState !== 'visible'"));
    assertTrue(script.contains("window.setInterval(pollHomeTasks, TASK_POLL_INTERVAL_MS)"));
    assertTrue(script.contains("window.clearInterval(homePollTimer)"));
    assertTrue(script.contains("document.addEventListener('visibilitychange'"));
    assertTrue(script.contains("window.addEventListener('pagehide', stopHomePolling)"));
  }

  private Group createGroup(String... usernames) {
    User admin = createUser(usernames[0]);
    Group group = groupMapper.save(new Group("ホーム同期テストグループ", admin.getId()));
    for (String username : usernames) {
      User user = username.equals(admin.getUsername()) ? admin : createUser(username);
      groupMapper.insertMembership(group.getId(), user.getId());
    }
    return group;
  }

  private User createUser(String username) {
    User user = new User(username, "encoded-password");
    userMapper.insert(user);
    return user;
  }

  private String readResource(String location) throws IOException {
    Resource resource = resourceLoader.getResource(location);
    try (InputStream input = resource.getInputStream()) {
      return new String(input.readAllBytes(), StandardCharsets.UTF_8);
    }
  }
}