package oit.is.team8.z14400;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.LocalDateTime;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.security.test.context.support.WithMockUser;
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
class TaskStatusUpdateTests {

  @Autowired
  private MockMvc mockMvc;

  @Autowired
  private TaskMapper taskMapper;

  @Autowired
  private GroupMapper groupMapper;

  @Autowired
  private UserMapper userMapper;

  @Test
  @WithMockUser(username = "alice")
  void 担当者本人は状態を進行中へ更新でき再取得できる() throws Exception {
    Group group = createGroup("alice", "bob");
    Task task = createTask(group, "alice", "未着手");

    mockMvc.perform(patch("/api/tasks/" + task.getId() + "/status")
        .with(csrf())
        .contentType(MediaType.APPLICATION_JSON)
        .content("""
            {"status":"進行中"}
            """))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.status").value("進行中"));

    Task saved = taskMapper.findById(task.getId());
    assertNotNull(saved);
    assertEquals("進行中", saved.getStatus());
    assertEquals("状態更新前の内容", saved.getContent());
    assertEquals("alice", saved.getAssignee());
  }

  @Test
  @WithMockUser(username = "bob")
  void 他メンバーは担当者タスクの状態を更新できない() throws Exception {
    Group group = createGroup("alice", "bob");
    Task task = createTask(group, "alice", "未着手");

    mockMvc.perform(patch("/api/tasks/" + task.getId() + "/status")
        .with(csrf())
        .contentType(MediaType.APPLICATION_JSON)
        .content("""
            {"status":"完了"}
            """))
        .andExpect(status().isForbidden());

    assertEquals("未着手", taskMapper.findById(task.getId()).getStatus());
  }

  @Test
  @WithMockUser(username = "alice")
  void 登録ユーザーと一致しない担当者文字列は更新できない() throws Exception {
    Group group = createGroup("alice", "bob");
    Task task = createTask(group, "unknown-user", "未着手");

    mockMvc.perform(patch("/api/tasks/" + task.getId() + "/status")
        .with(csrf())
        .contentType(MediaType.APPLICATION_JSON)
        .content("""
            {"status":"進行中"}
            """))
        .andExpect(status().isForbidden());

    assertEquals("未着手", taskMapper.findById(task.getId()).getStatus());
  }

  @Test
  @WithMockUser(username = "alice")
  void 許可されていない状態値は更新できない() throws Exception {
    Group group = createGroup("alice");
    Task task = createTask(group, "alice", "未着手");

    mockMvc.perform(patch("/api/tasks/" + task.getId() + "/status")
        .with(csrf())
        .contentType(MediaType.APPLICATION_JSON)
        .content("""
            {"status":"保留"}
            """))
        .andExpect(status().isBadRequest());

    assertEquals("未着手", taskMapper.findById(task.getId()).getStatus());
  }

  @Test
  @WithMockUser(username = "alice")
  void 状態値がない空のJSONでは更新できない() throws Exception {
    Group group = createGroup("alice");
    Task task = createTask(group, "alice", "未着手");

    mockMvc.perform(patch("/api/tasks/" + task.getId() + "/status")
        .with(csrf())
        .contentType(MediaType.APPLICATION_JSON)
        .content("{}"))
        .andExpect(status().isBadRequest());

    assertEquals("未着手", taskMapper.findById(task.getId()).getStatus());
  }

  @Test
  @WithMockUser(username = "alice")
  void 状態値がnullの場合は更新できない() throws Exception {
    Group group = createGroup("alice");
    Task task = createTask(group, "alice", "未着手");

    mockMvc.perform(patch("/api/tasks/" + task.getId() + "/status")
        .with(csrf())
        .contentType(MediaType.APPLICATION_JSON)
        .content("""
            {"status":null}
            """))
        .andExpect(status().isBadRequest());

    assertEquals("未着手", taskMapper.findById(task.getId()).getStatus());
  }

  private Task createTask(Group group, String assignee, String status) {
    Task task = new Task();
    task.setGroupId(group.getId());
    task.setCreator("alice");
    task.setContent("状態更新前の内容");
    task.setAssignee(assignee);
    task.setStatus(status);
    task.setStartAt(LocalDateTime.of(2026, 11, 15, 9, 0));
    task.setEndAt(LocalDateTime.of(2026, 11, 15, 10, 0));
    taskMapper.insert(task);
    return task;
  }

  private Group createGroup(String... usernames) {
    User admin = null;
    for (String username : usernames) {
      User user = new User(username, "encoded-password");
      userMapper.insert(user);
      if (admin == null) {
        admin = user;
      }
    }

    Group group = groupMapper.save(new Group("状態更新テストグループ", admin.getId()));
    for (String username : usernames) {
      User user = userMapper.findByUsername(username);
      groupMapper.insertMembership(group.getId(), user.getId());
    }
    return group;
  }
}
