package oit.is.team8.z14400;

import static org.hamcrest.Matchers.is;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.LocalDateTime;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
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
class GroupSummaryTests {

  @Autowired
  private MockMvc mockMvc;

  @Autowired
  private UserMapper userMapper;

  @Autowired
  private GroupMapper groupMapper;

  @Autowired
  private TaskMapper taskMapper;

  @Test
  @WithMockUser(username = "group-summary-user")
  void 所属グループ一覧に期限別のタスク件数と既存項目を返す() throws Exception {
    User user = createUser("group-summary-user");
    Group groupA = createGroup("期限集計A", user);
    Group groupB = createGroup("期限集計B", user);
    LocalDateTime now = LocalDateTime.now();

    createTask(groupA, "未着手", now.minusSeconds(1));
    createTask(groupA, "進行中", now.plusHours(23));
    createTask(groupA, "未着手", now.plusHours(25));
    createTask(groupA, "未着手", null);

    mockMvc.perform(get("/api/groups"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$", org.hamcrest.Matchers.hasSize(2)))
        .andExpect(jsonPath("$[0].id", is(groupA.getId().intValue())))
        .andExpect(jsonPath("$[0].name", is("期限集計A")))
        .andExpect(jsonPath("$[0].joinId", is(groupA.getJoinId())))
        .andExpect(jsonPath("$[0].adminUserId", is(user.getId().intValue())))
        .andExpect(jsonPath("$[0].canDissolve", is(true)))
        .andExpect(jsonPath("$[0].taskCount", is(4)))
        .andExpect(jsonPath("$[0].nearDeadlineCount", is(1)))
        .andExpect(jsonPath("$[0].overdueCount", is(1)))
        .andExpect(jsonPath("$[1].id", is(groupB.getId().intValue())))
        .andExpect(jsonPath("$[1].taskCount", is(0)))
        .andExpect(jsonPath("$[1].nearDeadlineCount", is(0)))
        .andExpect(jsonPath("$[1].overdueCount", is(0)));
  }

  @Test
  @WithMockUser(username = "group-summary-completed-user")
  void 完了済みタスクは総数だけに含め期限件数から除外する() throws Exception {
    User user = createUser("group-summary-completed-user");
    Group group = createGroup("完了タスク集計", user);
    LocalDateTime now = LocalDateTime.now();

    createTask(group, "完了", now.minusSeconds(1));
    createTask(group, "完了", now.plusHours(23));

    mockMvc.perform(get("/api/groups"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$[0].taskCount", is(2)))
        .andExpect(jsonPath("$[0].nearDeadlineCount", is(0)))
        .andExpect(jsonPath("$[0].overdueCount", is(0)));
  }

  private User createUser(String username) {
    User user = new User(username, "encoded-password");
    userMapper.insert(user);
    return user;
  }

  private Group createGroup(String name, User user) {
    Group group = groupMapper.save(new Group(name, user.getId()));
    groupMapper.insertMembership(group.getId(), user.getId());
    return group;
  }

  private Task createTask(Group group, String status, LocalDateTime endAt) {
    Task task = new Task();
    task.setGroupId(group.getId());
    task.setCreator("group-summary-user");
    task.setContent("集計対象タスク");
    task.setAssignee("group-summary-user");
    task.setStatus(status);
    task.setEndAt(endAt);
    taskMapper.insert(task);
    return task;
  }
}
