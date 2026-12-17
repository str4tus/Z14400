package oit.is.team8.z14400;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.matchesPattern;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.model;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.view;

import java.util.regex.Pattern;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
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
class WelcomeUserTests {
  @Autowired
  private MockMvc mockMvc;

  @Autowired
  private UserMapper userMapper;

  @Autowired
  private GroupMapper groupMapper;

  @Test
  @WithMockUser(username = "student1")
  void ログイン中ユーザー名をホーム画面の本文に表示する() throws Exception {
    mockMvc.perform(get("/home"))
        .andExpect(status().isOk())
        .andExpect(content().string(containsString("ようこそ、student1さん")))
        .andExpect(content().string(not(containsString("ようこそ、student2さん"))));
  }

  @Test
  @WithMockUser(username = "student2")
  void 別ユーザーでログインすると本人のユーザー名だけを表示する() throws Exception {
    mockMvc.perform(get("/home"))
        .andExpect(status().isOk())
        .andExpect(content().string(containsString("ようこそ、student2さん")))
        .andExpect(content().string(not(containsString("ようこそ、student1さん"))));
  }

  @Test
  @WithMockUser(username = "admin-user")
  void 管理者がグループ画面を開くとh1直下に本人のユーザー名を表示する() throws Exception {
    User admin = createUser("admin-user");
    User member = createUser("member-user");
    Group group = createGroup("開発チームA", "WLC001", admin, member);

    mockMvc.perform(get("/groups/" + group.getId()))
        .andExpect(status().isOk())
        .andExpect(view().name("group"))
        .andExpect(model().attribute("username", "admin-user"))
        .andExpect(content().string(matchesPattern(Pattern.compile(
            ".*<h1>開発チームA</h1>\\s*<p>ようこそ、admin-userさん</p>.*", Pattern.DOTALL))))
        .andExpect(content().string(not(containsString("ようこそ、member-userさん"))));
  }

  @Test
  @WithMockUser(username = "member-user")
  void 一般メンバーがグループ画面を開くとh1直下に本人のユーザー名を表示する() throws Exception {
    User admin = createUser("admin-user");
    User member = createUser("member-user");
    Group group = createGroup("開発チームB", "WLC002", admin, member);

    mockMvc.perform(get("/groups/" + group.getId()))
        .andExpect(status().isOk())
        .andExpect(view().name("group"))
        .andExpect(model().attribute("username", "member-user"))
        .andExpect(content().string(matchesPattern(Pattern.compile(
            ".*<h1>開発チームB</h1>\\s*<p>ようこそ、member-userさん</p>.*", Pattern.DOTALL))))
        .andExpect(content().string(not(containsString("ようこそ、admin-userさん"))));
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
