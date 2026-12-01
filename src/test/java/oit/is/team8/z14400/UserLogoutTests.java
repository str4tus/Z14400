package oit.is.team8.z14400;

import static org.hamcrest.Matchers.containsString;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestBuilders.formLogin;
import static org.springframework.security.test.web.servlet.response.SecurityMockMvcResultMatchers.authenticated;
import static org.springframework.security.test.web.servlet.response.SecurityMockMvcResultMatchers.unauthenticated;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.view;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

@SpringBootTest
@AutoConfigureMockMvc
class UserLogoutTests {
  @Autowired
  private MockMvc mockMvc;

  @Test
  void csrfトークン付きでログアウトするとセッションが破棄され完了画面へリダイレクトされる() throws Exception {
    MvcResult loginResult = mockMvc.perform(formLogin("/login").user("def1").password("def1"))
        .andExpect(authenticated().withUsername("def1"))
        .andReturn();
    MockHttpSession session = (MockHttpSession) loginResult.getRequest().getSession(false);
    assertNotNull(session);

    mockMvc.perform(post("/logout").session(session).with(csrf()))
        .andExpect(status().is3xxRedirection())
        .andExpect(redirectedUrl("/logout-complete"))
        .andExpect(unauthenticated());

    assertTrue(session.isInvalid());
  }

  @Test
  void 未認証でもログアウト完了画面とログイン画面および入口画面へのリンクを表示できる() throws Exception {
    mockMvc.perform(get("/logout-complete"))
        .andExpect(status().isOk())
        .andExpect(view().name("logout"))
        .andExpect(content().string(containsString("ログアウトしました")))
        .andExpect(content().string(containsString("href=\"/login\"")))
        .andExpect(content().string(containsString("href=\"/\"")))
        .andExpect(unauthenticated());
  }

  @Test
  void ログアウト後に保護されたホームへアクセスすると入口画面へリダイレクトされる() throws Exception {
    MvcResult loginResult = mockMvc.perform(formLogin("/login").user("def1").password("def1"))
        .andExpect(authenticated().withUsername("def1"))
        .andReturn();
    MockHttpSession session = (MockHttpSession) loginResult.getRequest().getSession(false);
    assertNotNull(session);

    mockMvc.perform(post("/logout").session(session).with(csrf()))
        .andExpect(status().is3xxRedirection())
        .andExpect(unauthenticated());

    mockMvc.perform(get("/home").session(session))
        .andExpect(status().is3xxRedirection())
        .andExpect(redirectedUrl("/"))
        .andExpect(unauthenticated());
  }
}