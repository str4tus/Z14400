package oit.is.team8.z14400;

import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.is;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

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
  void 別利用者が削除したタスクは次の複数グループ一覧取得で表示されない() throws Exception {
    Group firstGroup = createGroup("home-task-owner", "home-task-viewer");
    User owner = userMapper.findByUsername("home-task-owner");
    User viewer = userMapper.findByUsername("home-task-viewer");
    Group secondGroup = groupMapper.save(new Group("ホーム同期テストグループ2", owner.getId()));
    groupMapper.insertMembership(secondGroup.getId(), owner.getId());
    groupMapper.insertMembership(secondGroup.getId(), viewer.getId());

    Task deletedTask = new Task();
    deletedTask.setGroupId(firstGroup.getId());
    deletedTask.setCreator("home-task-owner");
    deletedTask.setContent("削除同期テスト");
    deletedTask.setAssignee("home-task-owner");
    deletedTask.setStatus("未着手");
    taskMapper.insert(deletedTask);

    Task remainingTask = new Task();
    remainingTask.setGroupId(secondGroup.getId());
    remainingTask.setCreator("home-task-owner");
    remainingTask.setContent("別グループ残存タスク");
    remainingTask.setAssignee("home-task-viewer");
    remainingTask.setStatus("進行中");
    taskMapper.insert(remainingTask);

    String groupIdsParam = firstGroup.getId() + "," + secondGroup.getId();

    mockMvc.perform(get("/api/tasks")
        .param("groupId", groupIdsParam)
        .with(user("home-task-viewer")))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$", hasSize(2)));

    mockMvc.perform(delete("/api/tasks/" + deletedTask.getId())
        .with(user("home-task-owner"))
        .with(csrf()))
        .andExpect(status().isNoContent());

    mockMvc.perform(get("/api/tasks")
        .param("groupId", groupIdsParam)
        .with(user("home-task-viewer")))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$", hasSize(1)))
        .andExpect(jsonPath("$[0].groupId", is(secondGroup.getId().intValue())))
        .andExpect(jsonPath("$[0].content", is("別グループ残存タスク")));
  }

  @Test
  void 期限間近は共通モジュールの24時間未満判定でタスク名だけを強調する() throws IOException {
    String homeScript = readResource("classpath:/static/home.js");
    String sharedViewScript = readResource("classpath:/static/task-item-view.js");
    String template = readResource("classpath:/templates/home.html");

    assertTrue(homeScript.contains("import { createTaskListItem, sortTasks } from './task-item-view.js'"));
    assertTrue(homeScript.contains("createTaskListItem(task, { now: deadlineCheckTime })"));
    assertTrue(sharedViewScript.contains("endAt - now < DEADLINE_WARNING_WINDOW_MS"));
    assertTrue(sharedViewScript.contains("nameSpan.classList.add('task-name-near-deadline')"));
    assertTrue(template.contains(".task-name-near-deadline"));
    assertTrue(template.contains("color: #c00"));
    assertTrue(template.contains("<script type=\"module\" src=\"/home.js\"></script>"));
  }

  @Test
  void 期限切れタスクは行全体をグレーアウトし完了タスクは強調対象外とする() throws IOException {
    String sharedViewScript = readResource("classpath:/static/task-item-view.js");
    String template = readResource("classpath:/templates/home.html");

    assertTrue(sharedViewScript.contains("if (task.status === '完了') return ''"));
    assertTrue(sharedViewScript.contains("if (now > endAt) return 'overdue'"));
    assertTrue(sharedViewScript.contains("item.classList.add('task-overdue')"));
    assertTrue(template.contains(".task-list"));
    assertTrue(template.contains(".task-item"));
    assertTrue(template.contains(".task-overdue"));
    assertTrue(template.contains("background-color: #eee"));
  }

  @Test
  void ホームが表示中だけ3秒間隔で同期しオンデマンド取得と404_403再同期およびpageshow再開を行う() throws IOException {
    String script = readResource("classpath:/static/home.js");

    assertTrue(script
        .contains("import { fetchAssignees, fetchTasks, getCurrentUsername, groupCsrfToken } from './task-api.js'"));
    assertFalse(script.contains("/api/tasks/home"));
    assertTrue(script.contains("const TASK_POLL_INTERVAL_MS = 3000"));
    assertTrue(script.contains("document.visibilityState !== 'visible'"));
    assertTrue(script.contains("window.setInterval(pollHomeTasks, TASK_POLL_INTERVAL_MS)"));
    assertTrue(script.contains("window.clearInterval(homePollTimer)"));
    assertTrue(script.contains("document.addEventListener('visibilitychange'"));
    assertTrue(script.contains("window.addEventListener('pagehide', stopHomePolling)"));
    assertTrue(script.contains("window.addEventListener('pageshow'"));
    assertTrue(script.contains("if (expandedGroupIds.size === 0)"));
    assertTrue(script.contains("fetchTasks(targetGroupIds, getTaskFilters())"));
    assertTrue(script.contains("fetchAssignees()"));
    assertTrue(script.contains("getCurrentUsername()"));
    assertTrue(script.contains("status === 404 || status === 403"));
    assertTrue(script.contains("loadGroups({ allowResync: false })"));
    assertTrue(script.contains("[statusFilter, assigneeFilter, deadlineFilter, sortFilter].forEach"));
    assertFalse(script.contains("sortFilter.value ="));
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
