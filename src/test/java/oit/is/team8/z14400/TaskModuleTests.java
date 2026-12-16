package oit.is.team8.z14400;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.is;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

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
class TaskModuleTests {

  @Autowired
  private MockMvc mockMvc;

  @Autowired
  private GroupMapper groupMapper;

  @Autowired
  private TaskMapper taskMapper;

  @Autowired
  private UserMapper userMapper;

  @Test
  @WithMockUser(username = "task-modules-user")
  void タスク一覧とフォームの各JavaScriptモジュールを配信する() throws Exception {
    mockMvc.perform(get("/task-list.js"))
        .andExpect(status().isOk())
        .andExpect(content().string(containsString("createTaskListView")))
        .andExpect(content().string(containsString("initializeTaskForm")));

    mockMvc.perform(get("/task-list-view.js"))
        .andExpect(status().isOk())
        .andExpect(content().string(containsString("export function createTaskListView")))
        .andExpect(content().string(containsString("filter-status")))
        .andExpect(content().string(containsString("filter-assignee")))
        .andExpect(content().string(containsString("filter-deadline")))
        .andExpect(content().string(containsString("sort-tasks")));

    mockMvc.perform(get("/task-form.js"))
        .andExpect(status().isOk())
        .andExpect(content().string(containsString("export function initializeTaskForm")))
        .andExpect(content().string(containsString("method: 'DELETE'")))
        .andExpect(content().string(containsString("method: isCreate ? 'POST' : 'PUT'")));
  }

  @Test
  @WithMockUser(username = "task-modules-admin")
  void 登録編集削除後に一覧APIへ反映され絞り込み条件を使える() throws Exception {
    Group group = createGroup("task-modules-admin");
    String groupId = group.getId().toString();

    mockMvc.perform(post("/api/tasks")
        .with(csrf())
        .contentType(MediaType.APPLICATION_JSON)
        .content("""
            {
              "groupId": %d,
              "content": "分割前タスク",
              "assignee": "task-modules-admin",
              "status": "未着手",
              "startAt": null,
              "endAt": null
            }
            """.formatted(group.getId())))
        .andExpect(status().isCreated());

    Task task = taskMapper.findAllByGroupId(group.getId()).get(0);
    mockMvc.perform(put("/api/tasks/" + task.getId())
        .with(csrf())
        .contentType(MediaType.APPLICATION_JSON)
        .content("""
            {
              "groupId": %d,
              "content": "分割後タスク",
              "assignee": "task-modules-admin",
              "status": "進行中",
              "startAt": null,
              "endAt": null
            }
            """.formatted(group.getId())))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.content", is("分割後タスク")));

    mockMvc.perform(get("/api/tasks")
        .param("groupId", groupId)
        .param("status", "進行中")
        .param("assignee", "task-modules-admin")
        .param("deadlineFilter", "noDeadline")
        .param("sort", "endAtAsc"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$", hasSize(1)))
        .andExpect(jsonPath("$[0].content", is("分割後タスク")));

    mockMvc.perform(delete("/api/tasks/" + task.getId()).with(csrf()))
        .andExpect(status().isNoContent());

    mockMvc.perform(get("/api/tasks").param("groupId", groupId))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$", hasSize(0)));
  }

  private Group createGroup(String username) {
    User admin = new User(username, "encoded-password");
    userMapper.insert(admin);
    Group group = groupMapper.save(new Group("タスクモジュールテスト", admin.getId()));
    groupMapper.insertMembership(group.getId(), admin.getId());
    return group;
  }
}
