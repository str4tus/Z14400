package oit.is.team8.z14400;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest
@AutoConfigureMockMvc
class WelcomeUserTests {
  @Autowired
  private MockMvc mockMvc;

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
}
