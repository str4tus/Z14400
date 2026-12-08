package oit.is.team8.z14400;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.everyItem;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.is;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.model;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.view;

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
class GroupPageTests {

  @Autowired
  private MockMvc mockMvc;

  @Autowired
  private UserMapper userMapper;

  @Autowired
  private GroupMapper groupMapper;

  @Autowired
  private TaskMapper taskMapper;

  @Test
  @WithMockUser(username = "group-page-admin")
  void 管理者がグループ画面を開くとグループ情報とタスク領域と解散ボタンが表示される() throws Exception {
    User admin = createUser("group-page-admin");
    Group group = createGroup("開発チームA", "ABC123", admin);

    mockMvc.perform(get("/groups/" + group.getId()))
        .andExpect(status().isOk())
        .andExpect(view().name("group"))
        .andExpect(model().attribute("canDissolve", true))
        .andExpect(content().string(containsString("data-group-id=\"" + group.getId() + "\"")))
        .andExpect(content().string(containsString("開発チームA")))
        .andExpect(content().string(containsString("ABC123")))
        .andExpect(content().string(containsString("id=\"copy-join-id-button\"")))
        .andExpect(content().string(containsString("id=\"copy-join-id-status\"")))
        .andExpect(content().string(containsString("href=\"/home\"")))
        .andExpect(content().string(containsString("id=\"task-list-zone\"")))
        .andExpect(content().string(containsString("id=\"task-form\"")))
        .andExpect(content().string(containsString("id=\"dissolve-group-button\"")))
        .andExpect(content().string(containsString("グループを解散")))
        .andExpect(content().string(containsString("/task-list.js")));
  }

  @Test
  @WithMockUser(username = "group-page-member")
  void 一般メンバーがグループ画面を開くと解散ボタンは表示されない() throws Exception {
    User admin = createUser("group-page-owner");
    User member = createUser("group-page-member");
    Group group = createGroup("開発チームB", "DEF456", admin, member);

    mockMvc.perform(get("/groups/" + group.getId()))
        .andExpect(status().isOk())
        .andExpect(view().name("group"))
        .andExpect(model().attribute("canDissolve", false))
        .andExpect(content().string(containsString("data-group-id=\"" + group.getId() + "\"")))
        .andExpect(content().string(containsString("開発チームB")))
        .andExpect(content().string(containsString("DEF456")))
        .andExpect(content().string(containsString("id=\"copy-join-id-button\"")))
        .andExpect(content().string(containsString("id=\"copy-join-id-status\"")))
        .andExpect(content().string(containsString("href=\"/home\"")))
        .andExpect(content().string(containsString("id=\"task-list-zone\"")))
        .andExpect(content().string(containsString("id=\"task-form\"")))
        .andExpect(content().string(not(containsString("dissolve-group-button"))))
        .andExpect(content().string(not(containsString("グループを解散"))));
  }

  @Test
  @WithMockUser(username = "group-page-home")
  void ホーム画面には参加IDコピー機能が表示されない() throws Exception {
    mockMvc.perform(get("/home"))
        .andExpect(status().isOk())
        .andExpect(view().name("home"))
        .andExpect(content().string(not(containsString("id=\"copy-join-id-button\""))));
  }

  @Test
  @WithMockUser(username = "group-page-member-tasks")
  void グループ画面の一般メンバーは対象グループのタスクだけ取得し自分のタスクだけ削除可能になる() throws Exception {
    User admin = createUser("group-page-admin-tasks");
    User member = createUser("group-page-member-tasks");
    Group targetGroup = createGroup("対象グループ", "GRP111", admin, member);
    Group otherGroup = createGroup("別グループ", "GRP222", admin, member);

    createTask(targetGroup, "group-page-admin-tasks", "管理者タスク");
    createTask(targetGroup, "group-page-member-tasks", "メンバータスク");
    createTask(otherGroup, "group-page-member-tasks", "別グループタスク");

    mockMvc.perform(get("/api/tasks").param("groupId", targetGroup.getId().toString()))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$[*].content", hasItem("管理者タスク")))
        .andExpect(jsonPath("$[*].content", hasItem("メンバータスク")))
        .andExpect(jsonPath("$[*].content", not(hasItem("別グループタスク"))))
        .andExpect(jsonPath("$[?(@.creator == 'group-page-admin-tasks')].canDelete", everyItem(is(false))))
        .andExpect(jsonPath("$[?(@.creator == 'group-page-member-tasks')].canDelete", everyItem(is(true))));
  }

  @Test
  @WithMockUser(username = "group-page-outsider")
  void 未所属ユーザーがグループ画面へアクセスするとホームへリダイレクトされる() throws Exception {
    User admin = createUser("group-page-admin-403");
    createUser("group-page-outsider");
    Group group = createGroup("非公開グループ", "SEC123", admin);

    mockMvc.perform(get("/groups/" + group.getId()))
        .andExpect(status().is3xxRedirection())
        .andExpect(redirectedUrl("/home?error=invalid-group"));
  }

  @Test
  @WithMockUser(username = "group-page-notfound")
  void 存在しないグループIDへアクセスするとホームへリダイレクトされる() throws Exception {
    createUser("group-page-notfound");

    mockMvc.perform(get("/groups/999999"))
        .andExpect(status().is3xxRedirection())
        .andExpect(redirectedUrl("/home?error=invalid-group"));
  }

  @Test
  @WithMockUser(username = "group-page-home-error")
  void 無効なグループURLのエラーをホーム画面に表示する() throws Exception {
    mockMvc.perform(get("/home").param("error", "invalid-group"))
        .andExpect(status().isOk())
        .andExpect(view().name("home"))
        .andExpect(content().string(containsString("無効なアドレスです(403)")));
  }

  @Test
  void 未認証でグループ画面へアクセスすると入口ページへリダイレクトされる() throws Exception {
    User admin = createUser("group-page-unauth-admin");
    Group group = createGroup("認証必須グループ", "AUT123", admin);

    mockMvc.perform(get("/groups/" + group.getId()))
        .andExpect(status().is3xxRedirection())
        .andExpect(redirectedUrl("/"));
  }

  private User createUser(String username) {
    User user = new User(username, "encoded-password");
    userMapper.insert(user);
    return user;
  }

  private Group createGroup(String name, String joinId, User admin, User... members) {
    Group group = groupMapper.save(new Group(name, joinId, admin.getId()));
    groupMapper.insertMembership(group.getId(), admin.getId());
    for (User member : members) {
      groupMapper.insertMembership(group.getId(), member.getId());
    }
    return group;
  }

  private void createTask(Group group, String creator, String content) {
    Task task = new Task();
    task.setGroupId(group.getId());
    task.setCreator(creator);
    task.setContent(content);
    task.setAssignee(creator);
    task.setStatus("未着手");
    task.setStartAt(LocalDateTime.of(2026, 12, 2, 10, 0));
    task.setEndAt(LocalDateTime.of(2026, 12, 2, 11, 0));
    taskMapper.insert(task);
  }
}
