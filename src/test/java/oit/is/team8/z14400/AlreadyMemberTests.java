package oit.is.team8.z14400;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.is;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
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
import oit.is.team8.z14400.model.User;
import oit.is.team8.z14400.model.UserMapper;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class AlreadyMemberTests {

  @Autowired
  private MockMvc mockMvc;

  @Autowired
  private UserMapper userMapper;

  @Autowired
  private GroupMapper groupMapper;

  @Test
  @WithMockUser(username = "already-member")
  void 所属済みグループへの参加は409となり所属数を変えない() throws Exception {
    User member = createUser("already-member");
    Group group = groupMapper.save(new Group("所属済みチーム", "DUP123", member.getId()));
    groupMapper.insertMembership(group.getId(), member.getId());

    mockMvc.perform(post("/api/groups/join")
        .with(csrf())
        .contentType(MediaType.APPLICATION_JSON)
        .content("{\"joinId\":\"DUP123\"}"))
        .andExpect(status().isConflict());

    mockMvc.perform(get("/api/groups"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$", org.hamcrest.Matchers.hasSize(1)))
        .andExpect(jsonPath("$[0].joinId", is("DUP123")));
    assertThat(groupMapper.countMembership(group.getId(), member.getId())).isEqualTo(1);
  }

  @Test
  @WithMockUser(username = "first-time-member")
  void 未所属グループへの初回参加は成功し所属一覧に追加される() throws Exception {
    User member = createUser("first-time-member");
    User admin = createUser("first-time-admin");
    Group group = groupMapper.save(new Group("初回参加チーム", "NEW123", admin.getId()));
    groupMapper.insertMembership(group.getId(), admin.getId());

    mockMvc.perform(post("/api/groups/join")
        .with(csrf())
        .contentType(MediaType.APPLICATION_JSON)
        .content("{\"joinId\":\"NEW123\"}"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.id", is(group.getId().intValue())));

    mockMvc.perform(get("/api/groups"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$", org.hamcrest.Matchers.hasSize(1)))
        .andExpect(jsonPath("$[0].joinId", is("NEW123")));
    assertThat(groupMapper.isMember(group.getId(), member.getId())).isTrue();
  }

  private User createUser(String username) {
    User user = new User(username, "encoded-password");
    userMapper.insert(user);
    return user;
  }
}
