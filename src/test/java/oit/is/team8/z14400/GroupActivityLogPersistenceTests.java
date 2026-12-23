package oit.is.team8.z14400;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.LocalDateTime;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.core.env.Environment;
import org.springframework.transaction.annotation.Transactional;

import oit.is.team8.z14400.model.Group;
import oit.is.team8.z14400.model.GroupActivityLog;
import oit.is.team8.z14400.model.GroupActivityLogMapper;
import oit.is.team8.z14400.model.GroupMapper;
import oit.is.team8.z14400.model.User;
import oit.is.team8.z14400.model.UserMapper;

@SpringBootTest
@Transactional
class GroupActivityLogPersistenceTests {

  @Autowired
  private GroupActivityLogMapper logMapper;

  @Autowired
  private GroupMapper groupMapper;

  @Autowired
  private UserMapper userMapper;

  @Autowired
  private Environment environment;

  @Test
  void 操作ログを保存して同じ値を読み戻せる() {
    Group group = createGroup("activity-log-save");

    GroupActivityLog log = createLog(group.getId(), "member-a", "UPDATE",
        "TASK", "10", "設計レビュー",
        LocalDateTime.of(2026, 12, 1, 10, 0), "未着手", "完了", "{\"priority\":1}");

    logMapper.insert(log);

    List<GroupActivityLog> saved = logMapper.findAllByGroupId(group.getId());
    assertEquals(1, saved.size());
    GroupActivityLog result = saved.get(0);
    assertEquals(group.getId(), result.getGroupId());
    assertEquals("member-a", result.getOperatorName());
    assertEquals("UPDATE", result.getActionType());
    assertEquals("TASK", result.getTargetType());
    assertEquals("10", result.getTargetIdentifier());
    assertEquals("設計レビュー", result.getTargetDisplayName());
    assertEquals("未着手", result.getBeforeValue());
    assertEquals("完了", result.getAfterValue());
    assertEquals("{\"priority\":1}", result.getDetailsJson());
  }

  @Test
  void 境界時刻以降だけを新しい順に取得できる() {
    Group group = createGroup("activity-log-range");
    LocalDateTime boundary = LocalDateTime.of(2026, 12, 1, 12, 0);

    logMapper.insert(createLog(group.getId(), "member-b", "CREATE", "TASK", "1", "旧タスク",
        boundary.minusHours(1), null, "作成", null));
    logMapper.insert(createLog(group.getId(), "member-b", "UPDATE", "TASK", "2", "境界タスク",
        boundary, null, "更新", null));
    logMapper.insert(createLog(group.getId(), "member-b", "DELETE", "TASK", "3", "新タスク",
        boundary.plusHours(1), "削除前", null, null));

    List<GroupActivityLog> result = logMapper.findByGroupIdSince(group.getId(), boundary);

    assertEquals(2, result.size());
    assertEquals("3", result.get(0).getTargetIdentifier());
    assertEquals("2", result.get(1).getTargetIdentifier());
  }

  @Test
  void グループ削除時に関連する操作ログも削除される() {
    Group group = createGroup("activity-log-cascade");
    logMapper.insert(createLog(group.getId(), "admin", "DISSOLVE", "GROUP",
        group.getId().toString(), group.getName(),
        LocalDateTime.now(), null, null, null));

    assertEquals(1, logMapper.findAllByGroupId(group.getId()).size());
    groupMapper.deleteGroup(group.getId());

    assertTrue(logMapper.findAllByGroupId(group.getId()).isEmpty());
  }

  @Test
  void H2インメモリ設定を使用しアプリ再起動時にログが残らない設計である() {
    String datasourceUrl = environment.getProperty("spring.datasource.url");
    assertTrue(datasourceUrl != null);
    assertTrue(datasourceUrl.startsWith("jdbc:h2:mem:"));
  }

  private Group createGroup(String username) {
    User admin = new User(username, "encoded-password");
    userMapper.insert(admin);
    return groupMapper.save(new Group("操作ログテスト" + username, admin.getId()));
  }

  private GroupActivityLog createLog(Long groupId, String operatorName, String actionType,
      String targetType, String targetIdentifier, String targetDisplayName,
      LocalDateTime operatedAt, String beforeValue, String afterValue, String detailsJson) {
    GroupActivityLog log = new GroupActivityLog();
    log.setGroupId(groupId);
    log.setOperatorName(operatorName);
    log.setActionType(actionType);
    log.setTargetType(targetType);
    log.setTargetIdentifier(targetIdentifier);
    log.setTargetDisplayName(targetDisplayName);
    log.setOperatedAt(operatedAt);
    log.setBeforeValue(beforeValue);
    log.setAfterValue(afterValue);
    log.setDetailsJson(detailsJson);
    return log;
  }
}
