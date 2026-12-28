package oit.is.team8.z14400;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.LocalDateTime;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import oit.is.team8.z14400.model.Group;
import oit.is.team8.z14400.model.GroupActivityLog;
import oit.is.team8.z14400.model.GroupActivityLogMapper;
import oit.is.team8.z14400.model.GroupMapper;
import oit.is.team8.z14400.model.Task;
import oit.is.team8.z14400.model.TaskMapper;
import oit.is.team8.z14400.model.User;
import oit.is.team8.z14400.model.UserMapper;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class TaskActivityLogTests {

  @Autowired
  private MockMvc mockMvc;

  @Autowired
  private TaskMapper taskMapper;

  @Autowired
  private GroupMapper groupMapper;

  @Autowired
  private UserMapper userMapper;

  @Autowired
  private GroupActivityLogMapper logMapper;

  @Test
  @WithMockUser(username = "task-log-member")
  void タスク作成成功時に作成ログを保存する() throws Exception {
    Group group = createGroup("task-log-member");

    mockMvc.perform(post("/api/tasks")
        .with(csrf())
        .contentType(MediaType.APPLICATION_JSON)
        .content("""
            {
              "groupId": %d,
              "content": "作成ログ対象",
              "assignee": "task-log-member",
              "status": "未着手",
              "startAt": "2026-12-28T09:00:00",
              "endAt": "2026-12-28T10:00:00"
            }
            """.formatted(group.getId())))
        .andExpect(status().isCreated());

    List<GroupActivityLog> logs = logMapper.findAllByGroupId(group.getId());
    assertThat(logs).hasSize(1);
    assertThat(logs.get(0).getActionType()).isEqualTo("CREATE");
    assertThat(logs.get(0).getTargetType()).isEqualTo("TASK");
    assertThat(logs.get(0).getOperatorName()).isEqualTo("task-log-member");
    assertThat(logs.get(0).getOperatedAt()).isNotNull();
    assertThat(logs.get(0).getTargetDisplayName()).isEqualTo("作成ログ対象");
    assertThat(logs.get(0).getDetailsJson())
        .contains("作成ログ対象", "task-log-member", "未着手");
  }

  @Test
  @WithMockUser(username = "task-log-member")
  void タスク編集時に変更した項目だけ変更前後を保存する() throws Exception {
    Group group = createGroup("task-log-member", "task-log-next");
    Task task = createTask(group, "task-log-member", "更新前", "未着手");

    mockMvc.perform(put("/api/tasks/" + task.getId())
        .with(csrf())
        .contentType(MediaType.APPLICATION_JSON)
        .content("""
            {
              "groupId": %d,
              "content": "更新後",
              "assignee": "task-log-next",
              "status": "進行中",
              "startAt": "2026-12-28T11:00:00",
              "endAt": "2026-12-28T12:00:00"
            }
            """.formatted(group.getId())))
        .andExpect(status().isOk());

    List<GroupActivityLog> logs = logMapper.findAllByGroupId(group.getId());
    assertThat(logs).hasSize(5);
    assertThat(logs).allSatisfy(log -> {
      assertThat(log.getActionType()).isEqualTo("UPDATE");
      assertThat(log.getTargetType()).isEqualTo("TASK");
      assertThat(log.getOperatorName()).isEqualTo("task-log-member");
    });
    assertThat(logs).anySatisfy(log -> {
      assertThat(log.getDetailsJson()).isEqualTo("{\"field\":\"content\"}");
      assertThat(log.getBeforeValue()).isEqualTo("更新前");
      assertThat(log.getAfterValue()).isEqualTo("更新後");
    });
    assertThat(logs).anySatisfy(log -> {
      assertThat(log.getDetailsJson()).isEqualTo("{\"field\":\"assignee\"}");
      assertThat(log.getBeforeValue()).isEqualTo("task-log-member");
      assertThat(log.getAfterValue()).isEqualTo("task-log-next");
    });
  }

  @Test
  @WithMockUser(username = "task-log-member")
  void 担当者本人の状態変更で変更前後の状態を保存する() throws Exception {
    Group group = createGroup("task-log-member");
    Task task = createTask(group, "task-log-member", "状態ログ対象", "未着手");

    mockMvc.perform(patch("/api/tasks/" + task.getId() + "/status")
        .with(csrf())
        .contentType(MediaType.APPLICATION_JSON)
        .content("{\"status\":\"進行中\"}"))
        .andExpect(status().isOk());

    List<GroupActivityLog> logs = logMapper.findAllByGroupId(group.getId());
    assertThat(logs).hasSize(1);
    assertThat(logs.get(0).getActionType()).isEqualTo("UPDATE");
    assertThat(logs.get(0).getBeforeValue()).isEqualTo("未着手");
    assertThat(logs.get(0).getAfterValue()).isEqualTo("進行中");
    assertThat(logs.get(0).getDetailsJson()).isEqualTo("{\"field\":\"status\"}");
  }

  @Test
  @WithMockUser(username = "task-log-member")
  void 削除成功時に削除前のタスク主要情報を保存する() throws Exception {
    Group group = createGroup("task-log-member");
    Task task = createTask(group, "task-log-member", "削除ログ対象", "完了");

    mockMvc.perform(delete("/api/tasks/" + task.getId()).with(csrf()))
        .andExpect(status().isNoContent());

    List<GroupActivityLog> logs = logMapper.findAllByGroupId(group.getId());
    assertThat(logs).hasSize(1);
    assertThat(logs.get(0).getActionType()).isEqualTo("DELETE");
    assertThat(logs.get(0).getTargetIdentifier()).isEqualTo(task.getId().toString());
    assertThat(logs.get(0).getTargetDisplayName()).isEqualTo("削除ログ対象");
    assertThat(logs.get(0).getBeforeValue())
        .contains("削除ログ対象", "task-log-member", "完了");
  }

  @Test
  @WithMockUser(username = "task-log-member")
  void 長文タスクでも表示名を255文字以内に切り詰めて作成ログを保存する() throws Exception {
    Group group = createGroup("task-log-member");
    String content = "あ".repeat(500);

    mockMvc.perform(post("/api/tasks")
        .with(csrf())
        .contentType(MediaType.APPLICATION_JSON)
        .content("""
            {
              "groupId": %d,
              "content": "%s",
              "assignee": "task-log-member",
              "status": "未着手",
              "startAt": "2026-12-28T09:00:00",
              "endAt": "2026-12-28T10:00:00"
            }
            """.formatted(group.getId(), content)))
        .andExpect(status().isCreated());

    List<GroupActivityLog> logs = logMapper.findAllByGroupId(group.getId());
    assertThat(logs).hasSize(1);
    assertThat(logs.get(0).getTargetDisplayName()).hasSize(255);
  }

  @Test
  @WithMockUser(username = "task-log-member")
  void 入力エラーと権限エラーではタスク操作ログを保存しない() throws Exception {
    Group group = createGroup("task-log-other", "task-log-member");
    Task task = createTask(group, "task-log-other", "権限ログ対象", "未着手");

    mockMvc.perform(post("/api/tasks")
        .with(csrf())
        .contentType(MediaType.APPLICATION_JSON)
        .content("""
            {
              "groupId": %d,
              "content": "不正な日時",
              "assignee": "task-log-member",
              "status": "未着手",
              "startAt": "2026-12-28T11:00:00",
              "endAt": "2026-12-28T10:00:00"
            }
            """.formatted(group.getId())))
        .andExpect(status().isBadRequest());

    mockMvc.perform(patch("/api/tasks/" + task.getId() + "/status")
        .with(csrf())
        .contentType(MediaType.APPLICATION_JSON)
        .content("{\"status\":\"進行中\"}"))
        .andExpect(status().isForbidden());

    mockMvc.perform(delete("/api/tasks/" + task.getId()).with(csrf()))
        .andExpect(status().isForbidden());

    assertThat(logMapper.findAllByGroupId(group.getId())).isEmpty();
  }

  private Task createTask(Group group, String assignee, String content, String status) {
    Task task = new Task();
    task.setGroupId(group.getId());
    task.setCreator(assignee);
    task.setContent(content);
    task.setAssignee(assignee);
    task.setStatus(status);
    task.setStartAt(LocalDateTime.of(2026, 12, 28, 9, 0));
    task.setEndAt(LocalDateTime.of(2026, 12, 28, 10, 0));
    taskMapper.insert(task);
    return task;
  }

  private Group createGroup(String... usernames) {
    User admin = null;
    for (String username : usernames) {
      User user = createUser(username);
      if (admin == null) {
        admin = user;
      }
    }

    Group group = groupMapper.save(new Group("タスク操作ログテスト", admin.getId()));
    for (String username : usernames) {
      User user = userMapper.findByUsername(username);
      groupMapper.insertMembership(group.getId(), user.getId());
    }
    return group;
  }

  private User createUser(String username) {
    User user = new User(username, "encoded-password");
    userMapper.insert(user);
    return user;
  }
}
