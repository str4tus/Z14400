package oit.is.team8.z14400;

import static org.hamcrest.Matchers.is;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.core.io.Resource;
import org.springframework.core.io.ResourceLoader;
import org.springframework.test.web.servlet.MockMvc;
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
class HomeTaskPriorityTests {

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
  void 共通並び替え関数は無し選択時だけ期限間近期限切れ通常の順に並べる() throws IOException {
    String sharedScript = readResource("classpath:/static/task-item-view.js");
    String homeScript = readResource("classpath:/static/home.js");

    assertTrue(sharedScript.contains("export function getTaskPriority(task, now = Date.now())"));
    assertTrue(sharedScript.contains("case 'near-deadline':\n      return 0"));
    assertTrue(sharedScript.contains("case 'overdue':\n      return 1"));
    assertTrue(sharedScript.contains("default:\n      return 2"));
    assertTrue(sharedScript.contains("export function sortTasks(tasks, sort = '', now = Date.now())"));
    assertTrue(sharedScript.contains("if (!sort)"));
    assertTrue(sharedScript.contains("getTaskPriority(first, now) - getTaskPriority(second, now)"));

    assertTrue(homeScript.contains("import { createTaskListItem, sortTasks } from './task-item-view.js'"));
    assertTrue(homeScript.contains("sortTasks("));
    assertTrue(homeScript.contains("sortFilter.value"));
    assertFalse(homeScript.contains("function getTaskPriority"));
  }

  @Test
  void ホーム画面の並び替え選択肢は無しを初期値とし登録順昇順降順を持つ() throws IOException {
    String template = readResource("classpath:/templates/home.html");
    String homeScript = readResource("classpath:/static/home.js");

    int noneIndex = template.indexOf("<option value=\"\">無し</option>");
    int orderIndex = template.indexOf("<option value=\"order\">登録順</option>");
    int ascIndex = template.indexOf("<option value=\"endAtAsc\">期限が近い順（昇順）</option>");
    int descIndex = template.indexOf("<option value=\"endAtDesc\">期限が遠い順（降順）</option>");

    assertTrue(noneIndex >= 0);
    assertTrue(orderIndex > noneIndex);
    assertTrue(ascIndex > orderIndex);
    assertTrue(descIndex > ascIndex);
    assertTrue(
        homeScript.contains("if (sortFilter.value && sortFilter.value !== 'order') filters.sort = sortFilter.value"));
    assertFalse(homeScript.contains("sortFilter.value ="));
  }

  @Test
  void 登録順昇順降順のAPI応答は期限優先を重ねずに各順序で返す() throws Exception {
    User member = new User("home-sort-user", "encoded-password");
    userMapper.insert(member);
    Group group = groupMapper.save(new Group("並び替え検証グループ", member.getId()));
    groupMapper.insertMembership(group.getId(), member.getId());

    LocalDateTime now = LocalDateTime.now();
    createTask(group, "通常タスク", now.plusDays(3));
    createTask(group, "期限なしタスク", null);
    createTask(group, "期限切れタスク", now.minusHours(2));
    createTask(group, "期限間近タスク", now.plusHours(5));

    mockMvc.perform(get("/api/tasks")
        .param("groupId", group.getId().toString())
        .with(user("home-sort-user")))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$[0].content", is("通常タスク")))
        .andExpect(jsonPath("$[1].content", is("期限なしタスク")))
        .andExpect(jsonPath("$[2].content", is("期限切れタスク")))
        .andExpect(jsonPath("$[3].content", is("期限間近タスク")));

    mockMvc.perform(get("/api/tasks")
        .param("groupId", group.getId().toString())
        .param("sort", "endAtAsc")
        .with(user("home-sort-user")))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$[0].content", is("期限切れタスク")))
        .andExpect(jsonPath("$[1].content", is("期限間近タスク")))
        .andExpect(jsonPath("$[2].content", is("通常タスク")))
        .andExpect(jsonPath("$[3].content", is("期限なしタスク")));

    mockMvc.perform(get("/api/tasks")
        .param("groupId", group.getId().toString())
        .param("sort", "endAtDesc")
        .with(user("home-sort-user")))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$[0].content", is("通常タスク")))
        .andExpect(jsonPath("$[1].content", is("期限間近タスク")))
        .andExpect(jsonPath("$[2].content", is("期限切れタスク")))
        .andExpect(jsonPath("$[3].content", is("期限なしタスク")));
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

  private void createTask(Group group, String content, LocalDateTime endAt) {
    Task task = new Task();
    task.setGroupId(group.getId());
    task.setCreator("home-sort-user");
    task.setContent(content);
    task.setAssignee("home-sort-user");
    task.setStatus("未着手");
    task.setEndAt(endAt);
    taskMapper.insert(task);
  }

  private String readResource(String location) throws IOException {
    Resource resource = resourceLoader.getResource(location);
    try (InputStream input = resource.getInputStream()) {
      return new String(input.readAllBytes(), StandardCharsets.UTF_8);
    }
  }
}
