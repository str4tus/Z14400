package oit.is.team8.z14400;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.everyItem;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.is;
import static org.hamcrest.Matchers.not;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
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
        .andExpect(content().string(containsString("type=\"module\" src=\"/task-list.js\"")));
  }

  @Test
  @WithMockUser(username = "group-modules-user")
  void グループ操作とメンバー同期のJavaScriptモジュールを配信する() throws Exception {
    mockMvc.perform(get("/group-actions.js"))
        .andExpect(status().isOk())
        .andExpect(content().string(containsString("createGroupActions")));

    mockMvc.perform(get("/member-sync.js"))
        .andExpect(status().isOk())
        .andExpect(content().string(containsString("startMemberSync")));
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

  @Test
  @WithMockUser(username = "combobox-ui-member")
  void グループ画面に担当者カスタムコンボボックス用のUI要素が含まれる() throws Exception {
    User admin = createUser("combobox-ui-admin");
    User member = createUser("combobox-ui-member");
    Group group = createGroup("コンボボックスUIチーム", "CMB001", admin, member);

    mockMvc.perform(get("/groups/" + group.getId()))
        .andExpect(status().isOk())
        .andExpect(content().string(containsString("id=\"assignee-combobox\"")))
        .andExpect(content().string(containsString("id=\"task-assignee\"")))
        .andExpect(content().string(containsString("role=\"combobox\"")))
        .andExpect(content().string(containsString("aria-controls=\"assignee-options\"")))
        .andExpect(content().string(containsString("id=\"assignee-options\"")))
        .andExpect(content().string(containsString("role=\"listbox\"")));
  }

  @Test
  @WithMockUser(username = "combobox-free-input-member")
  void 未参加メンバー名を手入力してタスクを登録および更新するとタスク一覧に反映される() throws Exception {
    User admin = createUser("combobox-free-input-admin");
    User member = createUser("combobox-free-input-member");
    Group group = createGroup("自由入力チーム", "CMB002", admin, member);

    mockMvc.perform(post("/api/tasks")
        .with(csrf())
        .contentType(MediaType.APPLICATION_JSON)
        .content("""
            {
              "groupId": %d,
              "content": "未参加メンバー担当タスク",
              "assignee": "参加予定の田中",
              "status": "未着手",
              "startAt": null,
              "endAt": null
            }
            """.formatted(group.getId())))
        .andExpect(status().isCreated())
        .andExpect(jsonPath("$.assignee", is("参加予定の田中")));

    mockMvc.perform(get("/api/tasks").param("groupId", group.getId().toString()))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$", hasSize(1)))
        .andExpect(jsonPath("$[0].content", is("未参加メンバー担当タスク")))
        .andExpect(jsonPath("$[0].assignee", is("参加予定の田中")));

    Task createdTask = taskMapper.findAllByGroupId(group.getId()).get(0);

    mockMvc.perform(put("/api/tasks/" + createdTask.getId())
        .with(csrf())
        .contentType(MediaType.APPLICATION_JSON)
        .content("""
            {
              "groupId": %d,
              "content": "未参加メンバー担当タスク",
              "assignee": "参加予定の佐藤",
              "status": "進行中",
              "startAt": null,
              "endAt": null
            }
            """.formatted(group.getId())))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.assignee", is("参加予定の佐藤")))
        .andExpect(jsonPath("$.status", is("進行中")));

    mockMvc.perform(get("/api/tasks").param("groupId", group.getId().toString()))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$", hasSize(1)))
        .andExpect(jsonPath("$[0].assignee", is("参加予定の佐藤")))
        .andExpect(jsonPath("$[0].status", is("進行中")));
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

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class GroupPageMemberTests {

  @Autowired
  private MockMvc mockMvc;

  @Autowired
  private UserMapper userMapper;

  @Autowired
  private GroupMapper groupMapper;

  @Test
  @WithMockUser(username = "member-list-admin")
  void 所属メンバー一覧APIで管理者と一般メンバーを判定できる() throws Exception {
    User admin = createUser("member-list-admin");
    User member = createUser("member-list-member");
    Group group = createGroup("メンバー一覧チーム", "MEM001", admin, member);

    mockMvc.perform(get("/api/groups/" + group.getId() + "/members"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.adminUserId", is(admin.getId().intValue())))
        .andExpect(jsonPath("$.currentUserId", is(admin.getId().intValue())))
        .andExpect(jsonPath("$.canDissolve", is(true)))
        .andExpect(jsonPath("$.members[0].username", is("member-list-admin")))
        .andExpect(jsonPath("$.members[0].admin", is(true)))
        .andExpect(jsonPath("$.members[1].username", is("member-list-member")))
        .andExpect(jsonPath("$.members[1].admin", is(false)));

    mockMvc.perform(get("/groups/" + group.getId()))
        .andExpect(status().isOk())
        .andExpect(content().string(containsString("id=\"member-list-zone\"")))
        .andExpect(content().string(containsString("id=\"member-list\"")));
  }

  @Test
  @WithMockUser(username = "member-list-joiner")
  void 新しいメンバー参加後に所属メンバー一覧へ追加される() throws Exception {
    User admin = createUser("member-list-existing-admin");
    User joiner = createUser("member-list-joiner");
    Group group = createGroup("参加同期チーム", "JOIN54", admin);

    mockMvc.perform(get("/api/groups/" + group.getId() + "/members"))
        .andExpect(status().isForbidden());

    mockMvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post("/api/groups/join")
        .with(org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf())
        .contentType(org.springframework.http.MediaType.APPLICATION_JSON)
        .content("{\"joinId\":\"JOIN54\"}"))
        .andExpect(status().isOk());

    mockMvc.perform(get("/api/groups/" + group.getId() + "/members"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.members[*].id", hasItem(joiner.getId().intValue())))
        .andExpect(jsonPath("$.members[*].username", hasItem("member-list-joiner")));
  }

  @Test
  @WithMockUser(username = "member-list-outsider")
  void 未所属ユーザーは所属メンバー一覧APIを取得できない() throws Exception {
    createUser("member-list-outsider");
    User admin = createUser("member-list-private-admin");
    Group group = createGroup("非公開メンバー一覧", "PRV123", admin);

    mockMvc.perform(get("/api/groups/" + group.getId() + "/members"))
        .andExpect(status().isForbidden());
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
}
