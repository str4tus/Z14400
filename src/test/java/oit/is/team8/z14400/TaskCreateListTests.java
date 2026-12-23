package oit.is.team8.z14400;

import static org.hamcrest.Matchers.containsInAnyOrder;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.is;
import static org.hamcrest.Matchers.notNullValue;
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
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
class TaskCreateListTests {

  @Autowired
  private MockMvc mockMvc;

  @Autowired
  private GroupMapper groupMapper;

  @Autowired
  private UserMapper userMapper;

  @Autowired
  private TaskMapper taskMapper;

  @Test
  @WithMockUser(username = "task-user")
  void 登録したタスクを一覧で確認できる() throws Exception {
    Group group = createGroup("task-user");
    mockMvc.perform(post("/api/tasks")
        .contentType(MediaType.APPLICATION_JSON)
        .with(csrf())
        .content("""
            {
              "groupId": %d,
              "content": "仕様書を作成する",
              "assignee": "task-user",
              "status": "未着手",
              "startAt": "2026-11-15T09:00:00",
              "endAt": "2026-11-15T12:00:00"
            }
            """.formatted(group.getId())))
        .andExpect(status().isCreated())
        .andExpect(jsonPath("$.content", is("仕様書を作成する")))
        .andExpect(jsonPath("$.assignee", is("task-user")))
        .andExpect(jsonPath("$.status", is("未着手")))
        .andExpect(jsonPath("$.startAt", is("2026-11-15T09:00:00")))
        .andExpect(jsonPath("$.endAt", is("2026-11-15T12:00:00")));

    mockMvc.perform(get("/api/tasks").param("groupId", group.getId().toString()))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$", hasSize(1)))
        .andExpect(jsonPath("$[0].content", is("仕様書を作成する")))
        .andExpect(jsonPath("$[0].assignee", is("task-user")))
        .andExpect(jsonPath("$[0].status", is("未着手")))
        .andExpect(jsonPath("$[0].startAt", is("2026-11-15T09:00:00")))
        .andExpect(jsonPath("$[0].endAt", is("2026-11-15T12:00:00")));
  }

  @Test
  @WithMockUser(username = "task-user")
  void 日時を任意に入力してタスクを登録できる() throws Exception {
    Group group = createGroup("task-user");
    mockMvc.perform(post("/api/tasks")
        .contentType(MediaType.APPLICATION_JSON)
        .with(csrf())
        .content("""
            {
              "groupId": %d,
              "content": "タスクA",
              "assignee": "task-user",
              "status": "未着手",
              "startAt": "2026-11-15T09:00:00",
              "endAt": "2026-11-15T12:00:00"
            }
            """.formatted(group.getId())))
        .andExpect(status().isCreated())
        .andExpect(jsonPath("$.content", is("タスクA")))
        .andExpect(jsonPath("$.assignee", is("task-user")))
        .andExpect(jsonPath("$.status", is("未着手")))
        .andExpect(jsonPath("$.startAt", is("2026-11-15T09:00:00")))
        .andExpect(jsonPath("$.endAt", is("2026-11-15T12:00:00")));

    mockMvc.perform(post("/api/tasks")
        .contentType(MediaType.APPLICATION_JSON)
        .with(csrf())
        .content("""
            {
              "groupId": %d,
              "content": "タスクB",
              "assignee": "task-user",
              "status": "未着手",
              "startAt": null,
              "endAt": null
            }
            """.formatted(group.getId())))
        .andExpect(status().isCreated())
        .andExpect(jsonPath("$.content", is("タスクB")))
        .andExpect(jsonPath("$.assignee", is("task-user")))
        .andExpect(jsonPath("$.status", is("未着手")))
        .andExpect(jsonPath("$.startAt", nullValue()))
        .andExpect(jsonPath("$.endAt", nullValue()));

    mockMvc.perform(get("/api/tasks").param("groupId", group.getId().toString()))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$", hasSize(2)))
        .andExpect(jsonPath("$[1].content", is("タスクB")))
        .andExpect(jsonPath("$[1].assignee", is("task-user")))
        .andExpect(jsonPath("$[1].status", is("未着手")))
        .andExpect(jsonPath("$[1].startAt", nullValue()))
        .andExpect(jsonPath("$[1].endAt", nullValue()));
  }

  @Test
  @WithMockUser(username = "task-user")
  void タスクの編集と更新ができる() throws Exception {
    Group group = createGroup("task-user");
    mockMvc.perform(post("/api/tasks")
        .contentType(MediaType.APPLICATION_JSON)
        .with(csrf())
        .content("""
            {
              "groupId": %d,
              "content": "タスクA",
              "assignee": "task-user",
              "status": "未着手",
              "startAt": "2026-11-15T09:00:00",
              "endAt": "2026-11-15T12:00:00"
            }
            """.formatted(group.getId())))
        .andExpect(status().isCreated());

    mockMvc.perform(get("/api/tasks").param("groupId", group.getId().toString()))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$", hasSize(1)))
        .andExpect(jsonPath("$[0].content", is("タスクA")))
        .andExpect(jsonPath("$[0].assignee", is("task-user")))
        .andExpect(jsonPath("$[0].status", is("未着手")))
        .andExpect(jsonPath("$[0].startAt", is("2026-11-15T09:00:00")))
        .andExpect(jsonPath("$[0].endAt", is("2026-11-15T12:00:00")));

    Task createdTask = taskMapper.findAllByGroupId(group.getId()).get(0);

    mockMvc.perform(put("/api/tasks/" + createdTask.getId())
        .contentType(MediaType.APPLICATION_JSON)
        .with(csrf())
        .content("""
            {
              "groupId": %d,
              "content": "タスクA-更新",
              "assignee": "task-user",
              "status": "進行中",
              "startAt": "2026-11-15T10:00:00",
              "endAt": "2026-11-15T11:00:00"
            }
            """.formatted(group.getId())))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.content", is("タスクA-更新")))
        .andExpect(jsonPath("$.assignee", is("task-user")))
        .andExpect(jsonPath("$.status", is("進行中")))
        .andExpect(jsonPath("$.startAt", is("2026-11-15T10:00:00")))
        .andExpect(jsonPath("$.endAt", is("2026-11-15T11:00:00")));

    mockMvc.perform(get("/api/tasks").param("groupId", group.getId().toString()))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$", hasSize(1)))
        .andExpect(jsonPath("$[0].content", is("タスクA-更新")))
        .andExpect(jsonPath("$[0].assignee", is("task-user")))
        .andExpect(jsonPath("$[0].status", is("進行中")))
        .andExpect(jsonPath("$[0].startAt", is("2026-11-15T10:00:00")))
        .andExpect(jsonPath("$[0].endAt", is("2026-11-15T11:00:00")));
  }

  @Test
  @WithMockUser(username = "task-user")
  void 日時未入力でタスクを登録できる() throws Exception {
    Group group = createGroup("task-user");
    mockMvc.perform(post("/api/tasks")
        .contentType(MediaType.APPLICATION_JSON)
        .with(csrf())
        .content("""
            {
              "groupId": %d,
              "content": "期限なしタスク",
              "assignee": "task-user",
              "status": "未着手",
              "startAt": null,
              "endAt": null
            }
            """.formatted(group.getId())))
        .andExpect(status().isCreated())
        .andExpect(jsonPath("$.startAt", nullValue()))
        .andExpect(jsonPath("$.endAt", nullValue()));
  }

  @Test
  @WithMockUser(username = "task-user")
  void 開始日時だけを登録すると終了日時は期限なしになる() throws Exception {
    Group group = createGroup("task-user");
    mockMvc.perform(post("/api/tasks")
        .contentType(MediaType.APPLICATION_JSON)
        .with(csrf())
        .content("""
            {
              "groupId": %d,
              "content": "開始日のみ",
              "assignee": "task-user",
              "status": "未着手",
              "startAt": "2026-11-15T09:00:00",
              "endAt": null
            }
            """.formatted(group.getId())))
        .andExpect(status().isCreated())
        .andExpect(jsonPath("$.startAt", is("2026-11-15T09:00:00")))
        .andExpect(jsonPath("$.endAt", nullValue()));
  }

  @Test
  @WithMockUser(username = "task-user")
  void 終了日時だけを登録すると開始日時に登録時刻が設定される() throws Exception {
    Group group = createGroup("task-user");
    mockMvc.perform(post("/api/tasks")
        .contentType(MediaType.APPLICATION_JSON)
        .with(csrf())
        .content("""
            {
              "groupId": %d,
              "content": "終了日のみ",
              "assignee": "task-user",
              "status": "未着手",
              "startAt": null,
              "endAt": "2099-11-15T12:00:00"
            }
            """.formatted(group.getId())))
        .andExpect(status().isCreated())
        .andExpect(jsonPath("$.startAt", notNullValue()))
        .andExpect(jsonPath("$.endAt", is("2099-11-15T12:00:00")));
  }

  @Test
  @WithMockUser(username = "task-user")
  void 開始日時より前の終了日時は登録できない() throws Exception {
    Group group = createGroup("task-user");
    mockMvc.perform(post("/api/tasks")
        .contentType(MediaType.APPLICATION_JSON)
        .with(csrf())
        .content("""
            {
              "groupId": %d,
              "content": "逆順日時",
              "assignee": "task-user",
              "status": "未着手",
              "startAt": "2026-11-15T12:00:00",
              "endAt": "2026-11-15T09:00:00"
            }
            """.formatted(group.getId())))
        .andExpect(status().isBadRequest());
  }

  @Test
  @WithMockUser(username = "task-user")
  void 既存タスクの日時を未入力へ更新できる() throws Exception {
    Group group = createGroup("task-user");
    Task task = new Task();
    task.setGroupId(group.getId());
    task.setCreator("task-user");
    task.setContent("更新前");
    task.setAssignee("task-user");
    task.setStatus("未着手");
    task.setStartAt(java.time.LocalDateTime.of(2026, 11, 15, 9, 0));
    task.setEndAt(java.time.LocalDateTime.of(2026, 11, 15, 12, 0));
    taskMapper.insert(task);

    mockMvc.perform(put("/api/tasks/" + task.getId())
        .contentType(MediaType.APPLICATION_JSON)
        .with(csrf())
        .content("""
            {
              "groupId": %d,
              "content": "更新後",
              "assignee": "task-user",
              "status": "完了",
              "startAt": null,
              "endAt": null
            }
            """.formatted(group.getId())))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.startAt", nullValue()))
        .andExpect(jsonPath("$.endAt", nullValue()));
  }

  @Test
  @WithMockUser(username = "task-user")
  void ホーム用タスク一覧は所属全グループのタスクだけを返す() throws Exception {
    Group firstGroup = createGroup("task-user");
    User anotherUser = new User("another-user", "encoded-password");
    userMapper.insert(anotherUser);

    Group secondGroup = groupMapper.save(new Group("別の所属グループ", anotherUser.getId()));
    groupMapper.insertMembership(secondGroup.getId(), anotherUser.getId());
    groupMapper.insertMembership(secondGroup.getId(), userMapper.findByUsername("task-user").getId());

    Group notMemberGroup = groupMapper.save(new Group("未所属グループ", anotherUser.getId()));
    groupMapper.insertMembership(notMemberGroup.getId(), anotherUser.getId());

    createTask(firstGroup, "所属グループのタスク", "task-user");
    createTask(secondGroup, "別グループのタスク", "another-user");
    createTask(notMemberGroup, "未所属グループのタスク", "another-user");

    mockMvc.perform(get("/api/tasks/home"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$", hasSize(2)))
        .andExpect(jsonPath("$[0].groupId", is(firstGroup.getId().intValue())))
        .andExpect(jsonPath("$[0].tasks", hasSize(1)))
        .andExpect(jsonPath("$[0].tasks[0].content", is("所属グループのタスク")))
        .andExpect(jsonPath("$[1].groupId", is(secondGroup.getId().intValue())))
        .andExpect(jsonPath("$[1].tasks", hasSize(1)))
        .andExpect(jsonPath("$[1].tasks[0].content", is("別グループのタスク")));
  }

  @Test
  @WithMockUser(username = "task-user")
  void ホーム用タスク一覧はタスクがない所属グループも返す() throws Exception {
    Group group = createGroup("task-user");

    mockMvc.perform(get("/api/tasks/home"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$", hasSize(1)))
        .andExpect(jsonPath("$[0].groupId", is(group.getId().intValue())))
        .andExpect(jsonPath("$[0].tasks", hasSize(0)));
  }

    @Test
    @WithMockUser(username = "task-user")
    void ホーム用タスク一覧を状態担当者期限で絞り込む() throws Exception {
    Group firstGroup = createGroup("task-user");
    User anotherUser = new User("another-user", "encoded-password");
    userMapper.insert(anotherUser);

    Group secondGroup = groupMapper.save(new Group("別の所属グループ", anotherUser.getId()));
    groupMapper.insertMembership(secondGroup.getId(), anotherUser.getId());
    groupMapper.insertMembership(secondGroup.getId(), userMapper.findByUsername("task-user").getId());

    Group emptyGroup = groupMapper.save(new Group("空のグループ", anotherUser.getId()));
    groupMapper.insertMembership(emptyGroup.getId(), anotherUser.getId());
    groupMapper.insertMembership(emptyGroup.getId(), userMapper.findByUsername("task-user").getId());

    createTask(firstGroup, "一致するタスク1", "alice", "進行中", LocalDateTime.now().plusDays(1));
    createTask(firstGroup, "状態が異なる", "alice", "未着手", LocalDateTime.now().plusDays(1));
    createTask(firstGroup, "担当者が異なる", "bob", "進行中", LocalDateTime.now().plusDays(1));
    createTask(firstGroup, "期限なし", "alice", "進行中", null);
    createTask(firstGroup, "期限切れ", "alice", "完了", LocalDateTime.now().minusDays(1));
    createTask(secondGroup, "一致するタスク2", "alice", "進行中", LocalDateTime.now().plusDays(2));

    mockMvc.perform(get("/api/tasks/home")
      .param("status", "進行中")
      .param("assignee", "alice")
      .param("deadlineFilter", "hasDeadline"))
      .andExpect(status().isOk())
      .andExpect(jsonPath("$", hasSize(3)))
      .andExpect(jsonPath("$[0].groupId", is(firstGroup.getId().intValue())))
      .andExpect(jsonPath("$[0].tasks", hasSize(1)))
      .andExpect(jsonPath("$[0].tasks[0].content", is("一致するタスク1")))
      .andExpect(jsonPath("$[1].groupId", is(secondGroup.getId().intValue())))
      .andExpect(jsonPath("$[1].tasks", hasSize(1)))
      .andExpect(jsonPath("$[1].tasks[0].content", is("一致するタスク2")))
      .andExpect(jsonPath("$[2].groupId", is(emptyGroup.getId().intValue())))
      .andExpect(jsonPath("$[2].tasks", hasSize(0)));

    mockMvc.perform(get("/api/tasks/home").param("deadlineFilter", "noDeadline"))
      .andExpect(status().isOk())
      .andExpect(jsonPath("$[0].tasks", hasSize(1)))
      .andExpect(jsonPath("$[0].tasks[0].content", is("期限なし")));

    mockMvc.perform(get("/api/tasks/home").param("deadlineFilter", "overdue"))
      .andExpect(status().isOk())
      .andExpect(jsonPath("$[0].tasks", hasSize(1)))
      .andExpect(jsonPath("$[0].tasks[0].content", is("期限切れ")));
    }

    @Test
    @WithMockUser(username = "task-user")
    void ホーム用タスク一覧をグループごとに期限順で並び替えて期限なしを末尾にする() throws Exception {
    Group firstGroup = createGroup("task-user");
    User anotherUser = new User("another-user", "encoded-password");
    userMapper.insert(anotherUser);
    Group secondGroup = groupMapper.save(new Group("別の所属グループ", anotherUser.getId()));
    groupMapper.insertMembership(secondGroup.getId(), anotherUser.getId());
    groupMapper.insertMembership(secondGroup.getId(), userMapper.findByUsername("task-user").getId());

    LocalDateTime now = LocalDateTime.now();
    createTask(firstGroup, "登録順1", "task-user", "未着手", now.plusDays(10));
    createTask(firstGroup, "期限なし", "task-user", "未着手", null);
    createTask(firstGroup, "期限近い", "task-user", "未着手", now.plusDays(2));
    createTask(firstGroup, "期限中", "task-user", "未着手", now.plusDays(5));
    createTask(secondGroup, "別グループの登録順", "task-user", "未着手", now.plusDays(9));
    createTask(secondGroup, "別グループの期限なし", "task-user", "未着手", null);
    createTask(secondGroup, "別グループの期限近い", "task-user", "未着手", now.plusDays(3));

    mockMvc.perform(get("/api/tasks/home").param("sort", "order"))
      .andExpect(status().isOk())
      .andExpect(jsonPath("$[0].tasks[0].content", is("登録順1")))
      .andExpect(jsonPath("$[0].tasks[1].content", is("期限なし")))
      .andExpect(jsonPath("$[0].tasks[2].content", is("期限近い")))
      .andExpect(jsonPath("$[0].tasks[3].content", is("期限中")))
      .andExpect(jsonPath("$[1].tasks[0].content", is("別グループの登録順")))
      .andExpect(jsonPath("$[1].tasks[1].content", is("別グループの期限なし")));

    mockMvc.perform(get("/api/tasks/home").param("sort", "endAtAsc"))
      .andExpect(status().isOk())
      .andExpect(jsonPath("$[0].tasks[0].content", is("期限近い")))
      .andExpect(jsonPath("$[0].tasks[1].content", is("期限中")))
      .andExpect(jsonPath("$[0].tasks[2].content", is("登録順1")))
      .andExpect(jsonPath("$[0].tasks[3].content", is("期限なし")))
      .andExpect(jsonPath("$[1].tasks[0].content", is("別グループの期限近い")))
      .andExpect(jsonPath("$[1].tasks[1].content", is("別グループの登録順")))
      .andExpect(jsonPath("$[1].tasks[2].content", is("別グループの期限なし")));

    mockMvc.perform(get("/api/tasks/home").param("sort", "endAtDesc"))
      .andExpect(status().isOk())
      .andExpect(jsonPath("$[0].tasks[0].content", is("登録順1")))
      .andExpect(jsonPath("$[0].tasks[1].content", is("期限中")))
      .andExpect(jsonPath("$[0].tasks[2].content", is("期限近い")))
      .andExpect(jsonPath("$[0].tasks[3].content", is("期限なし")))
      .andExpect(jsonPath("$[1].tasks[0].content", is("別グループの登録順")))
      .andExpect(jsonPath("$[1].tasks[1].content", is("別グループの期限近い")))
      .andExpect(jsonPath("$[1].tasks[2].content", is("別グループの期限なし")));
    }

      @Test
      @WithMockUser(username = "task-user")
      void タスク一覧を状態担当者期限で絞り込める() throws Exception {
      Group group = createGroup("task-user");
      createTask(group, "条件一致", "alice", "進行中", LocalDateTime.now().plusDays(1));
      createTask(group, "状態不一致", "alice", "未着手", LocalDateTime.now().plusDays(1));
      createTask(group, "担当者不一致", "bob", "進行中", LocalDateTime.now().plusDays(1));
      createTask(group, "期限なし", "alice", "進行中", null);
      createTask(group, "期限切れ", "alice", "完了", LocalDateTime.now().minusDays(1));

      mockMvc.perform(get("/api/tasks")
        .param("groupId", group.getId().toString())
        .param("status", "進行中")
        .param("assignee", "alice")
        .param("deadlineFilter", "hasDeadline"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$", hasSize(1)))
        .andExpect(jsonPath("$[0].content", is("条件一致")));

      mockMvc.perform(get("/api/tasks")
        .param("groupId", group.getId().toString())
        .param("deadlineFilter", "noDeadline"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$", hasSize(1)))
        .andExpect(jsonPath("$[0].content", is("期限なし")));

      mockMvc.perform(get("/api/tasks")
        .param("groupId", group.getId().toString())
        .param("deadlineFilter", "overdue"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$", hasSize(1)))
        .andExpect(jsonPath("$[0].content", is("期限切れ")));
      }

      @Test
      @WithMockUser(username = "task-user")
      void タスク一覧を期限順に並び替えて期限なしを末尾にする() throws Exception {
      Group group = createGroup("task-user");
      createTask(group, "登録順1", "task-user", "未着手", LocalDateTime.now().plusDays(10));
      createTask(group, "期限なし", "task-user", "未着手", null);
      createTask(group, "期限近い", "task-user", "未着手", LocalDateTime.now().plusDays(2));
      createTask(group, "期限中", "task-user", "未着手", LocalDateTime.now().plusDays(5));

      mockMvc.perform(get("/api/tasks")
        .param("groupId", group.getId().toString())
        .param("sort", "order"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$[0].content", is("登録順1")))
        .andExpect(jsonPath("$[1].content", is("期限なし")))
        .andExpect(jsonPath("$[2].content", is("期限近い")))
        .andExpect(jsonPath("$[3].content", is("期限中")));

      mockMvc.perform(get("/api/tasks")
        .param("groupId", group.getId().toString())
        .param("sort", "endAtAsc"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$[0].content", is("期限近い")))
        .andExpect(jsonPath("$[1].content", is("期限中")))
        .andExpect(jsonPath("$[2].content", is("登録順1")))
        .andExpect(jsonPath("$[3].content", is("期限なし")));

      mockMvc.perform(get("/api/tasks")
        .param("groupId", group.getId().toString())
        .param("sort", "endAtDesc"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$[0].content", is("登録順1")))
        .andExpect(jsonPath("$[1].content", is("期限中")))
        .andExpect(jsonPath("$[2].content", is("期限近い")))
        .andExpect(jsonPath("$[3].content", is("期限なし")));
      }

  @Test
  @WithMockUser(username = "task-user")
  void 複数グループ指定で各グループ権限に応じたcanDelete付きタスク一覧を取得できる() throws Exception {
    Group groupA = createGroup("task-user");
    User anotherUser = new User("another-user", "encoded-password");
    userMapper.insert(anotherUser);
    User taskUser = userMapper.findByUsername("task-user");
    groupMapper.insertMembership(groupA.getId(), anotherUser.getId());

    Group groupB = groupMapper.save(new Group("別グループB", anotherUser.getId()));
    groupMapper.insertMembership(groupB.getId(), anotherUser.getId());
    groupMapper.insertMembership(groupB.getId(), taskUser.getId());

    // groupA: task-userが管理者のため他人のタスクも削除可能
    createTask(groupA, "グループA-他人作成", "another-user");
    // groupB: task-userは一般メンバーのため自分作成のみ削除可能
    createTask(groupB, "グループB-自分作成", "task-user");
    createTask(groupB, "グループB-他人作成", "another-user");

    mockMvc.perform(get("/api/tasks")
        .param("groupId", groupA.getId() + "," + groupB.getId()))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$", hasSize(3)))
        .andExpect(jsonPath("$[0].groupId", is(groupA.getId().intValue())))
        .andExpect(jsonPath("$[0].content", is("グループA-他人作成")))
        .andExpect(jsonPath("$[0].canDelete", is(true)))
        .andExpect(jsonPath("$[1].groupId", is(groupB.getId().intValue())))
        .andExpect(jsonPath("$[1].content", is("グループB-自分作成")))
        .andExpect(jsonPath("$[1].canDelete", is(true)))
        .andExpect(jsonPath("$[2].groupId", is(groupB.getId().intValue())))
        .andExpect(jsonPath("$[2].content", is("グループB-他人作成")))
        .andExpect(jsonPath("$[2].canDelete", is(false)));
  }

  @Test
  @WithMockUser(username = "task-user")
  void 複数グループ指定でも絞り込みと並び替えが適用される() throws Exception {
    Group groupA = createGroup("task-user");
    User anotherUser = new User("another-user", "encoded-password");
    userMapper.insert(anotherUser);
    User taskUser = userMapper.findByUsername("task-user");

    Group groupB = groupMapper.save(new Group("別グループB", anotherUser.getId()));
    groupMapper.insertMembership(groupB.getId(), anotherUser.getId());
    groupMapper.insertMembership(groupB.getId(), taskUser.getId());

    LocalDateTime now = LocalDateTime.now();
    createTask(groupA, "A-期限遅い", "alice", "進行中", now.plusDays(5));
    createTask(groupA, "A-状態不一致", "alice", "未着手", now.plusDays(1));
    createTask(groupA, "A-担当者不一致", "bob", "進行中", now.plusDays(1));
    createTask(groupA, "A-期限なし", "alice", "進行中", null);
    createTask(groupB, "B-期限近い", "alice", "進行中", now.plusDays(2));
    createTask(groupB, "B-期限切れ", "alice", "進行中", now.minusDays(1));

    String groupIdsParam = groupA.getId() + "," + groupB.getId();

    mockMvc.perform(get("/api/tasks")
        .param("groupId", groupIdsParam)
        .param("status", "進行中")
        .param("assignee", "alice")
        .param("deadlineFilter", "hasDeadline")
        .param("sort", "endAtAsc"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$", hasSize(3)))
        .andExpect(jsonPath("$[0].content", is("B-期限切れ")))
        .andExpect(jsonPath("$[1].content", is("B-期限近い")))
        .andExpect(jsonPath("$[2].content", is("A-期限遅い")));

    mockMvc.perform(get("/api/tasks")
        .param("groupId", groupIdsParam)
        .param("status", "進行中")
        .param("assignee", "alice")
        .param("sort", "endAtDesc"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$", hasSize(4)))
        .andExpect(jsonPath("$[0].content", is("A-期限遅い")))
        .andExpect(jsonPath("$[1].content", is("B-期限近い")))
        .andExpect(jsonPath("$[2].content", is("B-期限切れ")))
        .andExpect(jsonPath("$[3].content", is("A-期限なし")));

    mockMvc.perform(get("/api/tasks")
        .param("groupId", groupIdsParam)
        .param("deadlineFilter", "noDeadline"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$", hasSize(1)))
        .andExpect(jsonPath("$[0].content", is("A-期限なし")));

    mockMvc.perform(get("/api/tasks")
        .param("groupId", groupIdsParam)
        .param("deadlineFilter", "overdue"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$", hasSize(1)))
        .andExpect(jsonPath("$[0].content", is("B-期限切れ")));
  }

  @Test
  @WithMockUser(username = "task-user")
  void 未所属グループを含む複数グループ指定は403になる() throws Exception {
    Group groupA = createGroup("task-user");
    User anotherUser = new User("another-user", "encoded-password");
    userMapper.insert(anotherUser);
    Group groupC = groupMapper.save(new Group("未所属グループC", anotherUser.getId()));
    groupMapper.insertMembership(groupC.getId(), anotherUser.getId());
    createTask(groupC, "未所属のタスク", "another-user");

    mockMvc.perform(get("/api/tasks")
        .param("groupId", groupA.getId() + "," + groupC.getId()))
        .andExpect(status().isForbidden());
  }

  @Test
  @WithMockUser(username = "task-user")
  void groupIdが空指定のときは400になる() throws Exception {
    createGroup("task-user");

    mockMvc.perform(get("/api/tasks").param("groupId", ""))
        .andExpect(status().isBadRequest());
  }

  @Test
  @WithMockUser(username = "task-user")
  void 存在しないgroupIdを含む指定は404になる() throws Exception {
    Group groupA = createGroup("task-user");

    mockMvc.perform(get("/api/tasks").param("groupId", "999999"))
        .andExpect(status().isNotFound());

    mockMvc.perform(get("/api/tasks").param("groupId", groupA.getId() + ",999999"))
        .andExpect(status().isNotFound());
  }

  @Test
  @WithMockUser(username = "task-user")
  void 担当者一覧APIは所属グループ全体の重複なし担当者名だけを返す() throws Exception {
    Group groupA = createGroup("task-user");
    User anotherUser = new User("another-user", "encoded-password");
    userMapper.insert(anotherUser);
    User taskUser = userMapper.findByUsername("task-user");

    Group groupB = groupMapper.save(new Group("所属グループB", anotherUser.getId()));
    groupMapper.insertMembership(groupB.getId(), anotherUser.getId());
    groupMapper.insertMembership(groupB.getId(), taskUser.getId());

    Group groupC = groupMapper.save(new Group("未所属グループC", anotherUser.getId()));
    groupMapper.insertMembership(groupC.getId(), anotherUser.getId());

    createTask(groupA, "A1", "alice", "未着手", null);
    createTask(groupA, "A2", "bob", "進行中", null);
    createTask(groupB, "B1", "bob", "完了", null);
    createTask(groupB, "B2", "carol", "未着手", null);
    createTask(groupC, "C1", "dave", "未着手", null);

    mockMvc.perform(get("/api/tasks/assignees"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$", hasSize(3)))
        .andExpect(jsonPath("$", containsInAnyOrder("alice", "bob", "carol")));
  }

  @Test
  @WithMockUser(username = "task-user")
  void 所属グループにタスクがないとき担当者一覧APIは空配列を返す() throws Exception {
    createGroup("task-user");

    mockMvc.perform(get("/api/tasks/assignees"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$", hasSize(0)));
  }

  private Task createTask(Group group, String content, String creator) {
    Task task = new Task();
    task.setGroupId(group.getId());
    task.setCreator(creator);
    task.setContent(content);
    task.setAssignee(creator);
    task.setStatus("未着手");
    taskMapper.insert(task);
    return task;
  }

  private Task createTask(Group group, String content, String assignee, String status, LocalDateTime endAt) {
    Task task = new Task();
    task.setGroupId(group.getId());
    task.setCreator("task-user");
    task.setContent(content);
    task.setAssignee(assignee);
    task.setStatus(status);
    task.setEndAt(endAt);
    taskMapper.insert(task);
    return task;
  }

  private Group createGroup(String username) {
    User user = new User(username, "encoded-password");
    userMapper.insert(user);
    Group group = groupMapper.save(new Group("テストグループ", user.getId()));
    groupMapper.insertMembership(group.getId(), user.getId());
    return group;
  }
}
