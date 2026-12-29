package oit.is.team8.z14400;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.is;
import static org.hamcrest.Matchers.not;
import static org.hamcrest.Matchers.notNullValue;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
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
import oit.is.team8.z14400.model.GroupActivityLog;
import oit.is.team8.z14400.model.GroupActivityLogMapper;
import oit.is.team8.z14400.model.GroupMapper;
import oit.is.team8.z14400.model.User;
import oit.is.team8.z14400.model.UserMapper;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class GroupActivityLogViewTests {

  @Autowired
  private MockMvc mockMvc;

  @Autowired
  private UserMapper userMapper;

  @Autowired
  private GroupMapper groupMapper;

  @Autowired
  private GroupActivityLogMapper logMapper;

  @Test
  @WithMockUser(username = "activity-view-admin")
  void 管理者は直近30日のグループログを新しい順に取得できる() throws Exception {
    Group group = createGroup("activity-view-admin", "activity-view-member");
    Group otherGroup = createGroup("activity-view-other-admin");
    LocalDateTime now = LocalDateTime.now();
    createLog(group, "古いログ", now.minusDays(30).minusMinutes(1), "TASK", "UPDATE");
    createLog(group, "最近のログ", now.minusDays(30).plusMinutes(1), "TASK", "UPDATE");
    createLog(group, "最新ログ", now.minusMinutes(1), "USER", "JOIN");
    createLog(otherGroup, "別グループのログ", now, "TASK", "CREATE");

    mockMvc.perform(get("/api/groups/" + group.getId() + "/activity-logs"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$", hasSize(2)))
        .andExpect(jsonPath("$[0].targetDisplayName", is("最新ログ")))
        .andExpect(jsonPath("$[0].operatorName", is("activity-view-admin")))
        .andExpect(jsonPath("$[0].actionType", is("JOIN")))
        .andExpect(jsonPath("$[0].targetType", is("USER")))
        .andExpect(jsonPath("$[0].operatedAt", notNullValue()))
        .andExpect(jsonPath("$[1].targetDisplayName", is("最近のログ")))
        .andExpect(jsonPath("$[1].beforeValue", is("変更前")))
        .andExpect(jsonPath("$[1].afterValue", is("変更後")))
        .andExpect(jsonPath("$[1].detailsJson", is("{\"field\":\"status\"}")));
  }

  @Test
  @WithMockUser(username = "activity-view-member")
  void 一般メンバーはログ取得APIを利用できない() throws Exception {
    Group group = createGroup("activity-view-admin", "activity-view-member");
    createLog(group, "非公開ログ", LocalDateTime.now(), "TASK", "UPDATE");

    mockMvc.perform(get("/api/groups/" + group.getId() + "/activity-logs"))
        .andExpect(status().isForbidden());
  }

  @Test
  @WithMockUser(username = "activity-view-admin")
  void 管理者は権限のない他グループのログを取得できない() throws Exception {
    createGroup("activity-view-admin");
    Group otherGroup = createGroup("activity-view-other-admin");
    createLog(otherGroup, "別グループログ", LocalDateTime.now(), "TASK", "CREATE");

    mockMvc.perform(get("/api/groups/" + otherGroup.getId() + "/activity-logs"))
        .andExpect(status().isForbidden());
  }

  @Test
  @WithMockUser(username = "activity-view-admin")
  void 存在しないグループのログ取得は404になる() throws Exception {
    createUser("activity-view-admin");

    mockMvc.perform(get("/api/groups/999999/activity-logs"))
        .andExpect(status().isNotFound());
  }

  @Test
  @WithMockUser(username = "activity-view-admin")
  void グループ画面は管理者だけにログ導線を表示する() throws Exception {
    Group group = createGroup("activity-view-admin", "activity-view-member");

    mockMvc.perform(get("/groups/" + group.getId()))
        .andExpect(status().isOk())
        .andExpect(content().string(containsString("id=\"group-activity-log-zone\"")))
        .andExpect(content().string(containsString("操作ログを開く")))
        .andExpect(content().string(containsString("class=\"activity-log-list\"")))
        .andExpect(content().string(containsString("src=\"/group-activity-log.js\"")));

    mockMvc.perform(get("/group-activity-log.js"))
        .andExpect(status().isOk())
        .andExpect(content().contentTypeCompatibleWith(MediaType.parseMediaType("text/javascript")))
        .andExpect(content().string(containsString("activity-logs")))
        .andExpect(content().string(containsString("activity-log-summary")))
        .andExpect(content().string(containsString("activity-log-details")));
  }

  @Test
  @WithMockUser(username = "activity-view-member")
  void 一般メンバーのグループ画面にはログ導線を表示しない() throws Exception {
    Group group = createGroup("activity-view-admin", "activity-view-member");

    mockMvc.perform(get("/groups/" + group.getId()))
        .andExpect(status().isOk())
        .andExpect(content().string(not(containsString("group-activity-log-zone"))))
        .andExpect(content().string(not(containsString("操作ログを開く"))));
  }

  @Test
  @WithMockUser(username = "activity-view-admin")
  void グループ解散後は関連ログを削除しAPIから取得できない() throws Exception {
    Group group = createGroup("activity-view-admin");
    createLog(group, "解散対象ログ", LocalDateTime.now(), "GROUP", "UPDATE");

    mockMvc.perform(delete("/api/groups/" + group.getId()).with(csrf()))
        .andExpect(status().isNoContent());

    org.assertj.core.api.Assertions.assertThat(groupMapper.findById(group.getId())).isNull();
    org.assertj.core.api.Assertions.assertThat(logMapper.findAllByGroupId(group.getId())).isEmpty();
    mockMvc.perform(get("/api/groups/" + group.getId() + "/activity-logs"))
        .andExpect(status().isNotFound());
  }

  private Group createGroup(String adminUsername, String... memberUsernames) {
    User admin = createUser(adminUsername);
    Group group = groupMapper.save(new Group("操作ログ閲覧テスト", admin.getId()));
    groupMapper.insertMembership(group.getId(), admin.getId());
    for (String username : memberUsernames) {
      User member = createUser(username);
      groupMapper.insertMembership(group.getId(), member.getId());
    }
    return group;
  }

  private User createUser(String username) {
    User user = new User(username, "encoded-password");
    userMapper.insert(user);
    return user;
  }

  private void createLog(Group group, String displayName, LocalDateTime operatedAt,
      String targetType, String actionType) {
    GroupActivityLog log = new GroupActivityLog();
    log.setGroupId(group.getId());
    log.setOperatedAt(operatedAt);
    log.setOperatorName("activity-view-admin");
    log.setActionType(actionType);
    log.setTargetType(targetType);
    log.setTargetIdentifier("1");
    log.setTargetDisplayName(displayName);
    log.setBeforeValue("変更前");
    log.setAfterValue("変更後");
    log.setDetailsJson("{\"field\":\"status\"}");
    logMapper.insert(log);
  }
}
