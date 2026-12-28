package oit.is.team8.z14400.controller;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import oit.is.team8.z14400.model.Group;
import oit.is.team8.z14400.model.GroupActivityLog;
import oit.is.team8.z14400.model.GroupActivityLogMapper;
import oit.is.team8.z14400.model.GroupMapper;
import oit.is.team8.z14400.model.User;
import oit.is.team8.z14400.model.UserMapper;
import oit.is.team8.z14400.model.TaskMapper;

@RestController
@RequestMapping("/api/groups")
public class GroupController {

  private final GroupMapper groupMapper;
  private final UserMapper userMapper;
  private final TaskMapper taskMapper;
  private final GroupActivityLogMapper groupActivityLogMapper;

  public GroupController(GroupMapper groupMapper, UserMapper userMapper, TaskMapper taskMapper,
      GroupActivityLogMapper groupActivityLogMapper) {
    this.groupMapper = groupMapper;
    this.userMapper = userMapper;
    this.taskMapper = taskMapper;
    this.groupActivityLogMapper = groupActivityLogMapper;
  }

  @GetMapping("/csrf")
  public Map<String, String> csrfToken(CsrfToken csrfToken) {
    return Map.of("token", csrfToken.getToken());
  }

  @GetMapping
  public List<Group> list(@AuthenticationPrincipal UserDetails userDetails) {
    User user = requireUser(userDetails);
    LocalDateTime now = LocalDateTime.now();
    List<Group> groups = groupMapper.findGroupSummariesByUserId(
        user.getId(), now, now.plusHours(24));
    groups.forEach(group -> group.setCanDissolve(user.getId().equals(group.getAdminUserId())));
    return groups;
  }

  @PostMapping
  @ResponseStatus(HttpStatus.CREATED)
  public Group create(@RequestBody Map<String, String> body,
      @AuthenticationPrincipal UserDetails userDetails) {
    User user = requireUser(userDetails);
    String name = body.get("name");
    if (name == null || name.isBlank()) {
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "グループ名は必須です");
    }

    Group group = groupMapper.save(new Group(name.trim(), user.getId()));
    if (groupMapper.countMembership(group.getId(), user.getId()) == 0) {
      groupMapper.insertMembership(group.getId(), user.getId());
    }
    return group;
  }

  @PostMapping("/join")
  @Transactional
  public Group join(@RequestBody Map<String, String> body,
      @AuthenticationPrincipal UserDetails userDetails) {
    User user = requireUser(userDetails);
    String joinId = body.get("joinId");
    if (joinId == null || !joinId.matches(GroupMapper.JOIN_ID_PATTERN)) {
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "参加IDが無効です");
    }

    Group group = groupMapper.findByJoinId(joinId.toUpperCase());
    if (group == null) {
      throw new ResponseStatusException(HttpStatus.NOT_FOUND, "参加IDが無効です");
    }

    if (groupMapper.isMember(group.getId(), user.getId())) {
      throw new ResponseStatusException(HttpStatus.CONFLICT, "すでに参加済みです");
    }
    groupMapper.insertMembership(group.getId(), user.getId());
    groupActivityLogMapper.insert(createActivityLog(
        group, user, "JOIN", "USER", user, null, "MEMBER", null));
    return group;
  }

  @DeleteMapping("/{id}")
  @ResponseStatus(HttpStatus.NO_CONTENT)
  @Transactional
  public void dissolve(@PathVariable Long id,
      @AuthenticationPrincipal UserDetails userDetails) {
    User user = requireUser(userDetails);
    Group group = groupMapper.findById(id);
    if (group == null) {
      throw new ResponseStatusException(HttpStatus.NOT_FOUND);
    }
    if (!group.getAdminUserId().equals(user.getId())) {
      throw new ResponseStatusException(HttpStatus.FORBIDDEN);
    }

    taskMapper.deleteByGroupId(id);
    groupMapper.deleteMembershipByGroupId(id);
    groupMapper.deleteById(id);
  }

  @GetMapping("/{id}/members")
  public Map<String, Object> members(@PathVariable Long id,
      @AuthenticationPrincipal UserDetails userDetails) {
    User user = requireUser(userDetails);
    Group group = groupMapper.findById(id);
    if (group == null) {
      throw new ResponseStatusException(HttpStatus.NOT_FOUND);
    }
    if (!groupMapper.isMember(group.getId(), user.getId())) {
      throw new ResponseStatusException(HttpStatus.FORBIDDEN);
    }

    List<Map<String, Object>> members = new ArrayList<>();
    for (User member : groupMapper.findMembersByGroupId(group.getId())) {
      Map<String, Object> memberInfo = new java.util.HashMap<>();
      memberInfo.put("id", member.getId());
      memberInfo.put("username", member.getUsername());
      memberInfo.put("admin", member.getId().equals(group.getAdminUserId()));
      members.add(memberInfo);
    }

    return Map.of(
        "members", members,
        "adminUserId", group.getAdminUserId(),
        "currentUserId", user.getId(),
        "canDissolve", user.getId().equals(group.getAdminUserId()));
  }

  @DeleteMapping("/{id}/members/me")
  @ResponseStatus(HttpStatus.NO_CONTENT)
  @Transactional
  public void leave(@PathVariable Long id,
      @AuthenticationPrincipal UserDetails userDetails) {
    User user = requireUser(userDetails);
    Group group = groupMapper.findById(id);
    if (group == null) {
      throw new ResponseStatusException(HttpStatus.NOT_FOUND);
    }
    if (!groupMapper.isMember(group.getId(), user.getId())) {
      throw new ResponseStatusException(HttpStatus.FORBIDDEN);
    }
    if (group.getAdminUserId().equals(user.getId())) {
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
          "管理者は権限譲渡またはグループ解散が必要です");
    }

    groupMapper.deleteMembership(group.getId(), user.getId());
    groupActivityLogMapper.insert(createActivityLog(
        group, user, "LEAVE", "USER", user, "MEMBER", null, null));
  }

  @PutMapping("/{id}/admin")
  @Transactional
  public Map<String, Object> transferAdmin(@PathVariable Long id,
      @RequestBody(required = false) Map<String, Object> body,
      @AuthenticationPrincipal UserDetails userDetails) {
    User user = requireUser(userDetails);
    Group group = groupMapper.findById(id);
    if (group == null) {
      throw new ResponseStatusException(HttpStatus.NOT_FOUND);
    }
    if (!group.getAdminUserId().equals(user.getId())) {
      throw new ResponseStatusException(HttpStatus.FORBIDDEN);
    }

    Long targetAdminUserId = parseAdminUserId(body);
    if (targetAdminUserId == null) {
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "譲渡先のユーザーIDが必要です");
    }
    if (targetAdminUserId.equals(group.getAdminUserId())) {
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "現在の管理者自身には譲渡できません");
    }

    User targetMember = groupMapper.findMembersByGroupId(group.getId()).stream()
        .filter(member -> targetAdminUserId.equals(member.getId()))
        .findFirst()
        .orElseThrow(() -> new ResponseStatusException(HttpStatus.BAD_REQUEST,
            "譲渡先ユーザーはグループに所属していません"));

    groupMapper.updateAdminUserId(group.getId(), targetMember.getId());
    String detailsJson = "{\"oldAdminUserId\":" + user.getId()
        + ",\"newAdminUserId\":" + targetMember.getId() + "}";
    groupActivityLogMapper.insert(createActivityLog(
        group, user, "TRANSFER_ADMIN", "USER", targetMember,
        user.getUsername(), targetMember.getUsername(), detailsJson));

    return Map.of(
        "groupId", group.getId(),
        "adminUserId", targetMember.getId(),
        "adminUsername", targetMember.getUsername());
  }

  private Long parseAdminUserId(Map<String, Object> body) {
    if (body == null) {
      return null;
    }
    Object rawAdminUserId = body.get("adminUserId");
    if (rawAdminUserId == null) {
      return null;
    }
    if (rawAdminUserId instanceof Integer || rawAdminUserId instanceof Long) {
      return ((Number) rawAdminUserId).longValue();
    }
    if (rawAdminUserId instanceof String text && !text.isBlank()) {
      try {
        return Long.parseLong(text.trim());
      } catch (NumberFormatException e) {
        return null;
      }
    }
    return null;
  }

  private User requireUser(UserDetails userDetails) {
    if (userDetails == null) {
      throw new ResponseStatusException(HttpStatus.UNAUTHORIZED);
    }
    User user = userMapper.findByUsername(userDetails.getUsername());
    if (user == null) {
      throw new ResponseStatusException(HttpStatus.UNAUTHORIZED);
    }
    return user;
  }

  private GroupActivityLog createActivityLog(Group group, User operator, String actionType,
      String targetType, User targetUser, String beforeValue, String afterValue,
      String detailsJson) {
    GroupActivityLog log = new GroupActivityLog();
    log.setGroupId(group.getId());
    log.setOperatedAt(LocalDateTime.now());
    log.setOperatorName(operator.getUsername());
    log.setActionType(actionType);
    log.setTargetType(targetType);
    log.setTargetIdentifier(targetUser.getId().toString());
    log.setTargetDisplayName(targetUser.getUsername());
    log.setBeforeValue(beforeValue);
    log.setAfterValue(afterValue);
    log.setDetailsJson(detailsJson);
    return log;
  }
}
