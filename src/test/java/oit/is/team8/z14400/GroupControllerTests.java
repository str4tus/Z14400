package oit.is.team8.z14400;

import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.is;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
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
class GroupControllerTests {

  @Autowired
  private MockMvc mockMvc;

  @Autowired
  private UserMapper userMapper;

  @Autowired
  private GroupMapper groupMapper;

  @Autowired
  private TaskMapper taskMapper;

  @Test
  @WithMockUser(username = "group-admin-controller")
  void 管理者がグループを作成すると所属一覧と参加IDが確認できる() throws Exception {
    User admin = createUser("group-admin-controller");

    mockMvc.perform(post("/api/groups")
        .with(csrf())
        .contentType(MediaType.APPLICATION_JSON)
        .content("{\"name\":\"テストチーム\"}"))
        .andExpect(status().isCreated())
        .andExpect(jsonPath("$.name", is("テストチーム")))
        .andExpect(jsonPath("$.joinId").isString())
        .andExpect(jsonPath("$.adminUserId", is(admin.getId().intValue())));

    mockMvc.perform(get("/api/groups"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$", hasSize(1)))
        .andExpect(jsonPath("$[0].name", is("テストチーム")))
        .andExpect(jsonPath("$[0].joinId").isString());
  }

  @Test
  @WithMockUser(username = "group-member-controller")
  void 別ユーザーが有効な参加IDで参加すると所属一覧に追加される() throws Exception {
    User member = createUser("group-member-controller");
    User admin = createUser("group-admin-for-member");
    Group group = groupMapper.save(new Group("参加テストチーム", "MEMBER", admin.getId()));
    groupMapper.insertMembership(group.getId(), admin.getId());

    mockMvc.perform(post("/api/groups/join")
        .with(csrf())
        .contentType(MediaType.APPLICATION_JSON)
        .content("{\"joinId\":\"MEMBER\"}"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.id", is(group.getId().intValue())))
        .andExpect(jsonPath("$.name", is("参加テストチーム")));

    mockMvc.perform(get("/api/groups"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$", hasSize(1)))
        .andExpect(jsonPath("$[0].joinId", is("MEMBER")));

    org.assertj.core.api.Assertions.assertThat(groupMapper.isMember(group.getId(), member.getId())).isTrue();
  }

  @Test
  @WithMockUser(username = "invalid-join-controller")
  void 存在しない参加IDでは参加せずエラーになる() throws Exception {
    createUser("invalid-join-controller");

    mockMvc.perform(post("/api/groups/join")
        .with(csrf())
        .contentType(MediaType.APPLICATION_JSON)
        .content("{\"joinId\":\"NOID00\"}"))
        .andExpect(status().isNotFound());

    mockMvc.perform(get("/api/groups"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$", hasSize(0)));
  }

  @Test
  @WithMockUser(username = "invalid-format-controller")
  void 参加IDの形式が不正なら参加せずエラーになる() throws Exception {
    createUser("invalid-format-controller");

    mockMvc.perform(post("/api/groups/join")
        .with(csrf())
        .contentType(MediaType.APPLICATION_JSON)
        .content("{\"joinId\":\"BAD-ID\"}"))
        .andExpect(status().isBadRequest());
  }

  @Test
  @WithMockUser(username = "group-admin-controller")
  void 管理者がグループを削除できる() throws Exception {
    User admin = createUser("group-admin-controller");
    Group group = groupMapper.save(new Group("削除テストチーム", "DEL123", admin.getId()));
    groupMapper.insertMembership(group.getId(), admin.getId());

    mockMvc.perform(delete("/api/groups/" + group.getId()).with(csrf()))
        .andExpect(status().isNoContent());

    org.assertj.core.api.Assertions.assertThat(groupMapper.findById(group.getId())).isNull();
  }

  @Test
  @WithMockUser(username = "group-member-dissolve")
  void メンバーはグループを解散できない() throws Exception {
    User admin = createUser("group-admin-member-denied");
    User member = createUser("group-member-dissolve");
    Group group = groupMapper.save(new Group("メンバー拒否チーム", "MEM123", admin.getId()));
    groupMapper.insertMembership(group.getId(), admin.getId());
    groupMapper.insertMembership(group.getId(), member.getId());

    mockMvc.perform(delete("/api/groups/" + group.getId()).with(csrf()))
        .andExpect(status().isForbidden());

    org.assertj.core.api.Assertions.assertThat(groupMapper.findById(group.getId())).isNotNull();
  }

  @Test
  @WithMockUser(username = "reuse-admin")
  void 解散済みグループの参加IDでは再参加できない() throws Exception {
    User admin = createUser("reuse-admin");
    Group group = groupMapper.save(new Group("再利用拒否チーム", "OLD123", admin.getId()));
    groupMapper.insertMembership(group.getId(), admin.getId());

    mockMvc.perform(delete("/api/groups/" + group.getId()).with(csrf()))
        .andExpect(status().isNoContent());

    mockMvc.perform(post("/api/groups/join")
        .with(csrf())
        .contentType(MediaType.APPLICATION_JSON)
        .content("{\"joinId\":\"OLD123\"}"))
        .andExpect(status().isNotFound());
  }

  @Test
  @WithMockUser(username = "isolation-admin")
  void 解散対象の全タスクだけ削除して他グループのタスクを残す() throws Exception {
    User admin = createUser("isolation-admin");
    User otherAdmin = createUser("isolation-other-admin");
    Group target = groupMapper.save(new Group("解散対象", "TAR123", admin.getId()));
    Group other = groupMapper.save(new Group("解散対象外", "OTH123", otherAdmin.getId()));
    groupMapper.insertMembership(target.getId(), admin.getId());
    groupMapper.insertMembership(other.getId(), otherAdmin.getId());

    Task targetTask = createTask(target, "isolation-admin", "対象タスク");
    Task otherTask = createTask(other, "isolation-other-admin", "残すタスク");

    mockMvc.perform(delete("/api/groups/" + target.getId()).with(csrf()))
        .andExpect(status().isNoContent());

    org.assertj.core.api.Assertions.assertThat(taskMapper.findById(targetTask.getId())).isNull();
    org.assertj.core.api.Assertions.assertThat(taskMapper.findById(otherTask.getId())).isNotNull();
  }

  @Test
  @WithMockUser(username = "membership-admin")
  void 解散後は所属していたメンバーからグループが消える() throws Exception {
    User admin = createUser("membership-admin");
    User member = createUser("membership-member");
    Group group = groupMapper.save(new Group("所属削除チーム", "MBS123", admin.getId()));
    groupMapper.insertMembership(group.getId(), admin.getId());
    groupMapper.insertMembership(group.getId(), member.getId());

    org.assertj.core.api.Assertions.assertThat(groupMapper.findGroupsByUserId(member.getId())).hasSize(1);

    mockMvc.perform(delete("/api/groups/" + group.getId()).with(csrf()))
        .andExpect(status().isNoContent());

    org.assertj.core.api.Assertions.assertThat(groupMapper.findGroupsByUserId(member.getId())).isEmpty();
  }

  @Test
  @WithMockUser(username = "leave-member")
  void 一般メンバーは所属だけを解除してタスクを残して脱退できる() throws Exception {
    User admin = createUser("leave-admin");
    User member = createUser("leave-member");
    Group group = groupMapper.save(new Group("脱退テスト", "LEV123", admin.getId()));
    groupMapper.insertMembership(group.getId(), admin.getId());
    groupMapper.insertMembership(group.getId(), member.getId());
    Task task = createTask(group, "leave-member", "脱退後も残すタスク");

    mockMvc.perform(delete("/api/groups/" + group.getId() + "/members/me").with(csrf()))
        .andExpect(status().isNoContent());

    org.assertj.core.api.Assertions.assertThat(groupMapper.isMember(group.getId(), member.getId())).isFalse();
    org.assertj.core.api.Assertions.assertThat(groupMapper.findGroupsByUserId(member.getId())).isEmpty();
    org.assertj.core.api.Assertions.assertThat(taskMapper.findById(task.getId())).isNotNull();
    org.assertj.core.api.Assertions.assertThat(groupMapper.findById(group.getId())).isNotNull();
  }

  @Test
  @WithMockUser(username = "leave-admin-user")
  void 管理者は脱退APIを直接呼び出しても拒否される() throws Exception {
    User admin = createUser("leave-admin-user");
    Group group = groupMapper.save(new Group("管理者脱退拒否", "ADM123", admin.getId()));
    groupMapper.insertMembership(group.getId(), admin.getId());

    mockMvc.perform(delete("/api/groups/" + group.getId() + "/members/me").with(csrf()))
        .andExpect(status().isBadRequest());

    org.assertj.core.api.Assertions.assertThat(groupMapper.isMember(group.getId(), admin.getId())).isTrue();
  }

  @Test
  @WithMockUser(username = "leave-outsider")
  void 未所属ユーザーは脱退APIを直接呼び出しても拒否される() throws Exception {
    createUser("leave-outsider");
    User admin = createUser("leave-outsider-admin");
    Group group = groupMapper.save(new Group("未所属脱退拒否", "OUT123", admin.getId()));
    groupMapper.insertMembership(group.getId(), admin.getId());

    mockMvc.perform(delete("/api/groups/" + group.getId() + "/members/me").with(csrf()))
        .andExpect(status().isForbidden());
  }

  @Test
  @WithMockUser(username = "leave-not-found-user")
  void 存在しないグループの脱退APIは404になる() throws Exception {
    createUser("leave-not-found-user");

    mockMvc.perform(delete("/api/groups/999999/members/me").with(csrf()))
        .andExpect(status().isNotFound());
  }

  @Test
  @WithMockUser(username = "leave-button-member")
  void 一般メンバーのグループ画面には脱退ボタンが表示される() throws Exception {
    User admin = createUser("leave-button-admin");
    User member = createUser("leave-button-member");
    Group group = groupMapper.save(new Group("脱退ボタン", "BUT123", admin.getId()));
    groupMapper.insertMembership(group.getId(), admin.getId());
    groupMapper.insertMembership(group.getId(), member.getId());

    mockMvc.perform(get("/groups/" + group.getId()))
        .andExpect(status().isOk())
        .andExpect(content().string(org.hamcrest.Matchers.containsString("id=\"leave-group-button\"")))
        .andExpect(content().string(org.hamcrest.Matchers.containsString("グループを脱退")));
  }

  @Test
  @WithMockUser(username = "leave-button-admin")
  void 管理者のグループ画面には脱退ボタンが表示されない() throws Exception {
    User admin = createUser("leave-button-admin");
    Group group = groupMapper.save(new Group("管理者脱退ボタン", "ADM456", admin.getId()));
    groupMapper.insertMembership(group.getId(), admin.getId());

    mockMvc.perform(get("/groups/" + group.getId()))
        .andExpect(status().isOk())
        .andExpect(content().string(org.hamcrest.Matchers.not(org.hamcrest.Matchers.containsString("id=\"leave-group-button\""))))
        .andExpect(content().string(org.hamcrest.Matchers.not(org.hamcrest.Matchers.containsString("グループを脱退"))));
  }

  @Test
  @WithMockUser(username = "transfer-old-admin")
  void 管理者が他の所属メンバーへ管理者権限を譲渡するとDBと権限が交代する() throws Exception {
    User oldAdmin = createUser("transfer-old-admin");
    User newAdmin = createUser("transfer-new-admin");
    Group group = groupMapper.save(new Group("権限譲渡チーム", "TRN001", oldAdmin.getId()));
    groupMapper.insertMembership(group.getId(), oldAdmin.getId());
    groupMapper.insertMembership(group.getId(), newAdmin.getId());
    Task memberTask = createTask(group, "transfer-new-admin", "新管理者作成タスク");
    Task oldAdminTask = createTask(group, "transfer-old-admin", "旧管理者作成タスク");

    mockMvc.perform(put("/api/groups/" + group.getId() + "/admin")
        .with(csrf())
        .contentType(MediaType.APPLICATION_JSON)
        .content("{\"adminUserId\":" + newAdmin.getId() + "}"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.groupId", is(group.getId().intValue())))
        .andExpect(jsonPath("$.adminUserId", is(newAdmin.getId().intValue())))
        .andExpect(jsonPath("$.adminUsername", is("transfer-new-admin")));

    Group updated = groupMapper.findById(group.getId());
    org.assertj.core.api.Assertions.assertThat(updated.getAdminUserId()).isEqualTo(newAdmin.getId());

    // 旧管理者は一般メンバーとなり、他メンバー作成タスクの削除権や解散・再譲渡権を失う
    mockMvc.perform(get("/api/groups/" + group.getId() + "/members"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.adminUserId", is(newAdmin.getId().intValue())))
        .andExpect(jsonPath("$.canDissolve", is(false)))
        .andExpect(jsonPath("$.members[0].admin", is(false)))
        .andExpect(jsonPath("$.members[1].admin", is(true)));

    mockMvc.perform(get("/api/tasks").param("groupId", group.getId().toString()))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$[?(@.id == " + memberTask.getId() + ")].canDelete").value(org.hamcrest.Matchers.contains(false)))
        .andExpect(jsonPath("$[?(@.id == " + oldAdminTask.getId() + ")].canDelete").value(org.hamcrest.Matchers.contains(true)));

    mockMvc.perform(delete("/api/groups/" + group.getId()).with(csrf()))
        .andExpect(status().isForbidden());

    // 新管理者は全タスクの削除と権限再譲渡・グループ解散を実行できる
    mockMvc.perform(get("/api/groups/" + group.getId() + "/members")
        .with(user("transfer-new-admin")))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.canDissolve", is(true)))
        .andExpect(jsonPath("$.adminUserId", is(newAdmin.getId().intValue())));

    mockMvc.perform(get("/api/tasks")
        .param("groupId", group.getId().toString())
        .with(user("transfer-new-admin")))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$[?(@.id == " + oldAdminTask.getId() + ")].canDelete").value(org.hamcrest.Matchers.contains(true)));

    mockMvc.perform(delete("/api/tasks/" + oldAdminTask.getId())
        .with(csrf())
        .with(user("transfer-new-admin")))
        .andExpect(status().isNoContent());

    mockMvc.perform(delete("/api/groups/" + group.getId())
        .with(csrf())
        .with(user("transfer-new-admin")))
        .andExpect(status().isNoContent());
  }

  @Test
  @WithMockUser(username = "transfer-leave-old-admin")
  void 権限譲渡後の旧管理者はグループを脱退できる() throws Exception {
    User oldAdmin = createUser("transfer-leave-old-admin");
    User newAdmin = createUser("transfer-leave-new-admin");
    Group group = groupMapper.save(new Group("譲渡後脱退チーム", "TRN002", oldAdmin.getId()));
    groupMapper.insertMembership(group.getId(), oldAdmin.getId());
    groupMapper.insertMembership(group.getId(), newAdmin.getId());

    mockMvc.perform(put("/api/groups/" + group.getId() + "/admin")
        .with(csrf())
        .contentType(MediaType.APPLICATION_JSON)
        .content("{\"adminUserId\":" + newAdmin.getId() + "}"))
        .andExpect(status().isOk());

    mockMvc.perform(delete("/api/groups/" + group.getId() + "/members/me").with(csrf()))
        .andExpect(status().isNoContent());

    org.assertj.core.api.Assertions.assertThat(groupMapper.isMember(group.getId(), oldAdmin.getId())).isFalse();
    org.assertj.core.api.Assertions.assertThat(groupMapper.findById(group.getId()).getAdminUserId()).isEqualTo(newAdmin.getId());
  }

  @Test
  @WithMockUser(username = "transfer-denied-member")
  void 一般メンバーは管理者権限の譲渡APIを呼び出せず403になる() throws Exception {
    User admin = createUser("transfer-denied-admin");
    User member = createUser("transfer-denied-member");
    Group group = groupMapper.save(new Group("譲渡拒否チーム", "TRN003", admin.getId()));
    groupMapper.insertMembership(group.getId(), admin.getId());
    groupMapper.insertMembership(group.getId(), member.getId());

    mockMvc.perform(put("/api/groups/" + group.getId() + "/admin")
        .with(csrf())
        .contentType(MediaType.APPLICATION_JSON)
        .content("{\"adminUserId\":" + member.getId() + "}"))
        .andExpect(status().isForbidden());

    org.assertj.core.api.Assertions.assertThat(groupMapper.findById(group.getId()).getAdminUserId())
        .isEqualTo(admin.getId());
  }

  @Test
  @WithMockUser(username = "transfer-invalid-admin")
  void 未所属ユーザーや管理者自身や未指定への権限譲渡は400になり存在しないグループは404になる() throws Exception {
    User admin = createUser("transfer-invalid-admin");
    User outsider = createUser("transfer-invalid-outsider");
    Group group = groupMapper.save(new Group("不正譲渡チーム", "TRN004", admin.getId()));
    groupMapper.insertMembership(group.getId(), admin.getId());

    mockMvc.perform(put("/api/groups/" + group.getId() + "/admin")
        .with(csrf())
        .contentType(MediaType.APPLICATION_JSON)
        .content("{\"adminUserId\":" + outsider.getId() + "}"))
        .andExpect(status().isBadRequest());

    mockMvc.perform(put("/api/groups/" + group.getId() + "/admin")
        .with(csrf())
        .contentType(MediaType.APPLICATION_JSON)
        .content("{\"adminUserId\":" + admin.getId() + "}"))
        .andExpect(status().isBadRequest());

    mockMvc.perform(put("/api/groups/" + group.getId() + "/admin")
        .with(csrf())
        .contentType(MediaType.APPLICATION_JSON)
        .content("{}"))
        .andExpect(status().isBadRequest());

    mockMvc.perform(put("/api/groups/999999/admin")
        .with(csrf())
        .contentType(MediaType.APPLICATION_JSON)
        .content("{\"adminUserId\":" + outsider.getId() + "}"))
        .andExpect(status().isNotFound());
  }

  @Test
  @WithMockUser(username = "transfer-ui-admin")
  void 管理者と一般メンバーのグループ画面で権限譲渡UIの表示状態が切り替わる() throws Exception {
    User admin = createUser("transfer-ui-admin");
    User member = createUser("transfer-ui-member");
    Group group = groupMapper.save(new Group("譲渡UIチーム", "TRN005", admin.getId()));
    groupMapper.insertMembership(group.getId(), admin.getId());
    groupMapper.insertMembership(group.getId(), member.getId());

    mockMvc.perform(get("/groups/" + group.getId()))
        .andExpect(status().isOk())
        .andExpect(content().string(org.hamcrest.Matchers.containsString("id=\"transfer-admin-select\"")))
        .andExpect(content().string(org.hamcrest.Matchers.containsString("id=\"transfer-admin-button\"")))
        .andExpect(content().string(org.hamcrest.Matchers.containsString("管理者権限を譲渡")));

    mockMvc.perform(get("/groups/" + group.getId()).with(user("transfer-ui-member")))
        .andExpect(status().isOk())
        .andExpect(content().string(org.hamcrest.Matchers.not(org.hamcrest.Matchers.containsString("id=\"transfer-admin-select\""))))
        .andExpect(content().string(org.hamcrest.Matchers.not(org.hamcrest.Matchers.containsString("管理者権限を譲渡"))));
  }

  private User createUser(String username) {
    User user = new User(username, "encoded-password");
    userMapper.insert(user);
    return user;
  }

  private Task createTask(Group group, String username, String content) {
    Task task = new Task();
    task.setGroupId(group.getId());
    task.setCreator(username);
    task.setContent(content);
    task.setAssignee(username);
    task.setStatus("未着手");
    task.setStartAt(LocalDateTime.of(2026, 11, 21, 10, 0));
    task.setEndAt(LocalDateTime.of(2026, 11, 21, 11, 0));
    taskMapper.insert(task);
    return task;
  }
}
