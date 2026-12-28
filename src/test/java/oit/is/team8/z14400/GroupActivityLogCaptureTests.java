package oit.is.team8.z14400;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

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
import oit.is.team8.z14400.model.User;
import oit.is.team8.z14400.model.UserMapper;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class GroupActivityLogCaptureTests {

  @Autowired
  private MockMvc mockMvc;

  @Autowired
  private UserMapper userMapper;

  @Autowired
  private GroupMapper groupMapper;

  @Autowired
  private GroupActivityLogMapper logMapper;

  @Test
  @WithMockUser(username = "join-log-member")
  void 成功した参加操作をログへ記録する() throws Exception {
    User member = createUser("join-log-member");
    User admin = createUser("join-log-admin");
    Group group = groupMapper.save(new Group("参加ログ", "JIN001", admin.getId()));
    groupMapper.insertMembership(group.getId(), admin.getId());

    mockMvc.perform(post("/api/groups/join")
        .with(csrf())
        .contentType(MediaType.APPLICATION_JSON)
        .content("{\"joinId\":\"JIN001\"}"))
        .andExpect(status().isOk());

    List<GroupActivityLog> logs = logMapper.findAllByGroupId(group.getId());
    assertThat(logs).hasSize(1);
    assertThat(logs.get(0).getOperatorName()).isEqualTo(member.getUsername());
    assertThat(logs.get(0).getActionType()).isEqualTo("JOIN");
    assertThat(logs.get(0).getTargetType()).isEqualTo("USER");
    assertThat(logs.get(0).getTargetIdentifier()).isEqualTo(member.getId().toString());
    assertThat(logs.get(0).getTargetDisplayName()).isEqualTo(member.getUsername());
    assertThat(logs.get(0).getAfterValue()).isEqualTo("MEMBER");
  }

  @Test
  @WithMockUser(username = "leave-log-member")
  void 成功した脱退操作をログへ記録する() throws Exception {
    User admin = createUser("leave-log-admin");
    User member = createUser("leave-log-member");
    Group group = groupMapper.save(new Group("脱退ログ", "LEV001", admin.getId()));
    groupMapper.insertMembership(group.getId(), admin.getId());
    groupMapper.insertMembership(group.getId(), member.getId());

    mockMvc.perform(delete("/api/groups/" + group.getId() + "/members/me")
        .with(csrf()))
        .andExpect(status().isNoContent());

    List<GroupActivityLog> logs = logMapper.findAllByGroupId(group.getId());
    assertThat(logs).hasSize(1);
    assertThat(logs.get(0).getOperatorName()).isEqualTo(member.getUsername());
    assertThat(logs.get(0).getActionType()).isEqualTo("LEAVE");
    assertThat(logs.get(0).getTargetType()).isEqualTo("USER");
    assertThat(logs.get(0).getTargetIdentifier()).isEqualTo(member.getId().toString());
    assertThat(logs.get(0).getBeforeValue()).isEqualTo("MEMBER");
  }

  @Test
  @WithMockUser(username = "old-admin-log")
  void 成功した権限譲渡で旧管理者と新管理者をログへ記録する() throws Exception {
    User oldAdmin = createUser("old-admin-log");
    User newAdmin = createUser("new-admin-log");
    Group group = groupMapper.save(new Group("譲渡ログ", "TRN001", oldAdmin.getId()));
    groupMapper.insertMembership(group.getId(), oldAdmin.getId());
    groupMapper.insertMembership(group.getId(), newAdmin.getId());

    mockMvc.perform(put("/api/groups/" + group.getId() + "/admin")
        .with(csrf())
        .contentType(MediaType.APPLICATION_JSON)
        .content("{\"adminUserId\":" + newAdmin.getId() + "}"))
        .andExpect(status().isOk());

    List<GroupActivityLog> logs = logMapper.findAllByGroupId(group.getId());
    assertThat(logs).hasSize(1);
    assertThat(logs.get(0).getOperatorName()).isEqualTo(oldAdmin.getUsername());
    assertThat(logs.get(0).getActionType()).isEqualTo("TRANSFER_ADMIN");
    assertThat(logs.get(0).getTargetIdentifier()).isEqualTo(newAdmin.getId().toString());
    assertThat(logs.get(0).getBeforeValue()).isEqualTo(oldAdmin.getUsername());
    assertThat(logs.get(0).getAfterValue()).isEqualTo(newAdmin.getUsername());
    assertThat(logs.get(0).getDetailsJson())
        .contains(oldAdmin.getId().toString(), newAdmin.getId().toString());
  }

  @Test
  @WithMockUser(username = "failed-log-user")
  void 入力エラーと権限エラーでは成功操作ログを保存しない() throws Exception {
    User admin = createUser("failed-log-admin");
    createUser("failed-log-user");
    Group group = groupMapper.save(new Group("失敗ログ", "FAIL01", admin.getId()));
    groupMapper.insertMembership(group.getId(), admin.getId());

    mockMvc.perform(post("/api/groups/join")
        .with(csrf())
        .contentType(MediaType.APPLICATION_JSON)
        .content("{\"joinId\":\"BAD-ID\"}"))
        .andExpect(status().isBadRequest());

    mockMvc.perform(delete("/api/groups/" + group.getId() + "/members/me")
        .with(csrf()))
        .andExpect(status().isForbidden());

    mockMvc.perform(put("/api/groups/" + group.getId() + "/admin")
        .with(csrf())
        .contentType(MediaType.APPLICATION_JSON)
        .content("{\"adminUserId\":" + admin.getId() + "}"))
        .andExpect(status().isForbidden());

    assertThat(logMapper.findAllByGroupId(group.getId())).isEmpty();
  }

  @Test
  @WithMockUser(username = "failed-log-admin")
  void 権限譲渡の入力エラーでは成功操作ログを保存しない() throws Exception {
    User admin = createUser("failed-log-admin");
    Group group = groupMapper.save(new Group("譲渡失敗ログ", "FAIL02", admin.getId()));
    groupMapper.insertMembership(group.getId(), admin.getId());

    mockMvc.perform(put("/api/groups/" + group.getId() + "/admin")
        .with(csrf())
        .contentType(MediaType.APPLICATION_JSON)
        .content("{}"))
        .andExpect(status().isBadRequest());

    assertThat(logMapper.findAllByGroupId(group.getId())).isEmpty();
  }

  private User createUser(String username) {
    User user = new User(username, "encoded-password");
    userMapper.insert(user);
    return user;
  }
}
