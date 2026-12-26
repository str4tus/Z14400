package oit.is.team8.z14400;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.is;
import static org.hamcrest.Matchers.not;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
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
import org.springframework.http.MediaType;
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
class GroupDeadlinePollingTests {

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
  void 別利用者が登録更新削除したタスクは次のグループ一覧取得へ反映される() throws Exception {
    Group group = createGroup("group-sync-owner", "group-sync-viewer");
    String groupId = group.getId().toString();

    mockMvc.perform(post("/api/tasks")
        .with(user("group-sync-owner"))
        .with(csrf())
        .contentType(MediaType.APPLICATION_JSON)
        .content("""
            {
              "groupId": %d,
              "content": "同期前タスク",
              "assignee": "group-sync-owner",
              "status": "未着手",
              "startAt": "2026-12-18T10:00:00",
              "endAt": "2026-12-19T10:00:00"
            }
            """.formatted(group.getId())))
        .andExpect(status().isCreated());

    mockMvc.perform(get("/api/tasks").param("groupId", groupId).with(user("group-sync-viewer")))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$", hasSize(1)))
        .andExpect(jsonPath("$[0].content", is("同期前タスク")));

    Task task = taskMapper.findAllByGroupId(group.getId()).get(0);

    mockMvc.perform(put("/api/tasks/" + task.getId())
        .with(user("group-sync-owner"))
        .with(csrf())
        .contentType(MediaType.APPLICATION_JSON)
        .content("""
            {
              "groupId": %d,
              "content": "同期後タスク",
              "assignee": "group-sync-viewer",
              "status": "進行中",
              "startAt": "2026-12-18T10:00:00",
              "endAt": "2026-12-19T12:00:00"
            }
            """.formatted(group.getId())))
        .andExpect(status().isOk());

    mockMvc.perform(get("/api/tasks").param("groupId", groupId).with(user("group-sync-viewer")))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$[*].content", hasItem("同期後タスク")))
        .andExpect(jsonPath("$[*].status", hasItem("進行中")));

    mockMvc.perform(delete("/api/tasks/" + task.getId())
        .with(user("group-sync-owner"))
        .with(csrf()))
        .andExpect(status().isNoContent());

    mockMvc.perform(get("/api/tasks").param("groupId", groupId).with(user("group-sync-viewer")))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$", hasSize(0)))
        .andExpect(jsonPath("$[*].content", not(hasItem("同期後タスク"))));
  }

  @Test
  void 期限間近は24時間未満のタスク名だけを赤文字で表示する() throws IOException {
    String script = readResource("classpath:/static/task-item-view.js");
    String template = readResource("classpath:/templates/group.html");

    assertTrue(script.contains("export const DEADLINE_WARNING_WINDOW_MS = 24 * 60 * 60 * 1000"));
    assertTrue(script.contains("endAt - now < DEADLINE_WARNING_WINDOW_MS"));
    assertTrue(script.contains("nameSpan.classList.add('task-name-near-deadline')"));
    assertTrue(template.contains(".task-name-near-deadline"));
    assertTrue(template.contains("color: #c00"));
  }

  @Test
  void 期限切れタスクは行全体をグレーアウトし赤文字を付けず一覧に表示を維持する() throws Exception {
    Group group = createGroup("overdue-view-admin", "overdue-view-member");
    LocalDateTime pastEnd = LocalDateTime.now().minusSeconds(1);
    createTask(group, "overdue-view-admin", "期限切れ表示テスト", pastEnd.minusHours(1), pastEnd);

    mockMvc.perform(get("/api/tasks")
        .param("groupId", group.getId().toString())
        .with(user("overdue-view-member")))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$", hasSize(1)))
        .andExpect(jsonPath("$[0].content", is("期限切れ表示テスト")));

    String script = readResource("classpath:/static/task-item-view.js");
    String template = readResource("classpath:/templates/group.html");

    int overdueCheckIndex = script.indexOf("if (now > endAt) return 'overdue'");
    int nearDeadlineCheckIndex = script.indexOf("if (endAt - now < DEADLINE_WARNING_WINDOW_MS) return 'near-deadline'");
    assertTrue(overdueCheckIndex >= 0);
    assertTrue(nearDeadlineCheckIndex > overdueCheckIndex);
    assertTrue(script.contains("item.classList.add('task-overdue')"));
    assertTrue(script.contains("if (deadlineState === 'near-deadline')"));
    assertTrue(template.contains(".task-overdue"));
    assertTrue(template.contains("color: #777"));
    assertTrue(template.contains("background-color: #eee"));
  }

  @Test
  void 完了タスクは期限間近や期限切れ判定から除外され赤文字もグレーアウトも付かない() throws IOException {
    String script = readResource("classpath:/static/task-item-view.js");

    int completedCheckIndex = script.indexOf("if (task.status === '完了') return ''");
    int overdueCheckIndex = script.indexOf("if (now > endAt) return 'overdue'");
    int nearDeadlineCheckIndex = script.indexOf("if (endAt - now < DEADLINE_WARNING_WINDOW_MS) return 'near-deadline'");
    assertTrue(completedCheckIndex >= 0);
    assertTrue(overdueCheckIndex > completedCheckIndex);
    assertTrue(nearDeadlineCheckIndex > completedCheckIndex);
  }

  @Test
  void 共通タスク描画モジュールとタスク取得APIモジュールがグループ画面から利用される() throws Exception {
    mockMvc.perform(get("/task-item-view.js").with(user("common-module-user")))
        .andExpect(status().isOk())
        .andExpect(content().string(containsString("export const DEADLINE_WARNING_WINDOW_MS")))
        .andExpect(content().string(containsString("export function formatTaskDateTime")))
        .andExpect(content().string(containsString("export function getTaskDeadlineState")))
        .andExpect(content().string(containsString("export function getTaskPriority")))
        .andExpect(content().string(containsString("export function sortTasks")))
        .andExpect(content().string(containsString("export function createTaskListItem")))
        .andExpect(content().string(containsString("item.classList.add('task-item')")))
        .andExpect(content().string(containsString("nameSpan.classList.add('task-name')")))
        .andExpect(content().string(containsString("metaSpan.classList.add('task-meta')")))
        .andExpect(content().string(containsString("typeof onEdit === 'function'")))
        .andExpect(content().string(containsString("typeof onDelete === 'function' && task.canDelete")));

    String listViewScript = readResource("classpath:/static/task-list-view.js");
    assertTrue(listViewScript.contains("import { createTaskListItem } from './task-item-view.js'"));
    assertTrue(listViewScript
        .contains("import { fetchTasks, getCurrentUsername, redirectForGroupAccessError } from './task-api.js'"));
    assertTrue(listViewScript.contains("createTaskListItem(task, { now, onEdit, onDelete })"));
    assertTrue(listViewScript.contains("fetchTasks(groupId"));

    String apiScript = readResource("classpath:/static/task-api.js");
    assertTrue(apiScript.contains("export async function fetchTasks(groupIds, filters = {})"));
    assertTrue(apiScript.contains("Array.isArray(groupIds)"));
    assertTrue(apiScript.contains("params.append('groupId', String(id))"));
    assertTrue(apiScript.contains("export async function fetchAssignees()"));
    assertTrue(apiScript.contains("/api/tasks/assignees"));
    assertTrue(apiScript.contains("export function getCurrentUsername()"));
    assertTrue(apiScript.contains("export async function groupCsrfToken()"));
  }

  @Test
  void 権限を持つ利用者は期限切れタスクを編集および削除できる() throws Exception {
    Group group = createGroup("overdue-edit-admin", "overdue-edit-creator");
    LocalDateTime pastStart = LocalDateTime.now().minusHours(2);
    LocalDateTime pastEnd = LocalDateTime.now().minusSeconds(10);
    Task task = createTask(group, "overdue-edit-creator", "期限切れタスク", pastStart, pastEnd);

    mockMvc.perform(put("/api/tasks/" + task.getId())
        .with(user("overdue-edit-creator"))
        .with(csrf())
        .contentType(MediaType.APPLICATION_JSON)
        .content("""
            {
              "groupId": %d,
              "content": "期限切れ更新後タスク",
              "assignee": "overdue-edit-creator",
              "status": "完了",
              "startAt": "%s",
              "endAt": "%s"
            }
            """.formatted(group.getId(), pastStart.withNano(0), pastEnd.withNano(0))))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.content", is("期限切れ更新後タスク")))
        .andExpect(jsonPath("$.status", is("完了")));

    mockMvc.perform(delete("/api/tasks/" + task.getId())
        .with(user("overdue-edit-creator"))
        .with(csrf()))
        .andExpect(status().isNoContent());

    assertNull(taskMapper.findById(task.getId()));
  }

  @Test
  void 削除権限のない一般メンバーは期限切れタスクを削除できない() throws Exception {
    Group group = createGroup("overdue-auth-admin", "overdue-auth-member");
    LocalDateTime pastStart = LocalDateTime.now().minusHours(2);
    LocalDateTime pastEnd = LocalDateTime.now().minusMinutes(5);
    Task task = createTask(group, "overdue-auth-admin", "管理者の期限切れタスク", pastStart, pastEnd);

    mockMvc.perform(get("/api/tasks")
        .param("groupId", group.getId().toString())
        .with(user("overdue-auth-member")))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$[0].canDelete", is(false)));

    mockMvc.perform(delete("/api/tasks/" + task.getId())
        .with(user("overdue-auth-member"))
        .with(csrf()))
        .andExpect(status().isForbidden());
  }

  @Test
  void グループ画面が表示中だけ3秒間隔で同期し非表示や画面終了時は同期を停止する() throws IOException {
    String script = readResource("classpath:/static/task-list-view.js");

    assertTrue(script.contains("const TASK_POLL_INTERVAL_MS = 3000"));
    assertTrue(script.contains("document.visibilityState !== 'visible'"));
    assertTrue(script.contains("window.setInterval(pollTasks, TASK_POLL_INTERVAL_MS)"));
    assertTrue(script.contains("window.clearInterval(pollTimer)"));
    assertTrue(script.contains("document.addEventListener('visibilitychange'"));
    assertTrue(script.contains("window.addEventListener('pagehide', stopPolling)"));
    assertTrue(!script.contains("form.reset()"));
  }

  private Task createTask(Group group, String creator, String content,
      LocalDateTime startAt, LocalDateTime endAt) {
    Task task = new Task();
    task.setGroupId(group.getId());
    task.setCreator(creator);
    task.setContent(content);
    task.setAssignee(creator);
    task.setStatus("未着手");
    task.setStartAt(startAt);
    task.setEndAt(endAt);
    taskMapper.insert(task);
    return task;
  }

  private Group createGroup(String... usernames) {
    User admin = createUser(usernames[0]);
    Group group = groupMapper.save(new Group("グループ同期テスト", admin.getId()));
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
