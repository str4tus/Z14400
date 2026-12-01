package oit.is.team8.z14400.security;

import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

import oit.is.team8.z14400.model.User;
import oit.is.team8.z14400.model.UserMapper;

@Component
public class DefaultUserInitializer implements ApplicationRunner {
  private final UserMapper userMapper;
  private final PasswordEncoder passwordEncoder;

  public DefaultUserInitializer(UserMapper userMapper, PasswordEncoder passwordEncoder) {
    this.userMapper = userMapper;
    this.passwordEncoder = passwordEncoder;
  }

  @Override
  public void run(ApplicationArguments args) {
    registerIfMissing("def1", "def1");
    registerIfMissing("def2", "def2");
  }

  private void registerIfMissing(String username, String password) {
    if (userMapper.findByUsername(username) == null) {
      userMapper.insert(new User(username, passwordEncoder.encode(password)));
    }
  }
}
