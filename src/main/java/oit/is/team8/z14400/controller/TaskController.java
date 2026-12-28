package oit.is.team8.z14400.controller;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;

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
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import oit.is.team8.z14400.model.GroupActivityLog;
import oit.is.team8.z14400.model.GroupActivityLogMapper;
import oit.is.team8.z14400.model.Task;
import oit.is.team8.z14400.model.TaskMapper;
import oit.is.team8.z14400.model.Group;
import oit.is.team8.z14400.model.GroupMapper;
import oit.is.team8.z14400.model.User;
import oit.is.team8.z14400.model.UserMapper;

@RestController
@RequestMapping("/api/tasks")
public class TaskController {

  private final TaskMapper taskMapper;
  private final GroupMapper groupMapper;
  private final UserMapper userMapper;
  private final GroupActivityLogMapper groupActivityLogMapper;

  public TaskController(TaskMapper taskMapper, GroupMapper groupMapper, UserMapper userMapper,
      GroupActivityLogMapper groupActivityLogMapper) {
    this.taskMapper = taskMapper;
    this.groupMapper = groupMapper;
    this.userMapper = userMapper;
    this.groupActivityLogMapper = groupActivityLogMapper;
  }

  @GetMapping
  public List<Task> list(@RequestParam(name = "groupId") List<Long> groupIds,
      @RequestParam(name = "status", required = false) String status,
      @RequestParam(name = "assignee", required = false) String assignee,
      @RequestParam(name = "deadlineFilter", required = false) String deadlineFilter,
      @RequestParam(name = "sort", required = false) String sort,
      @AuthenticationPrincipal UserDetails user) {
    if (groupIds == null || groupIds.isEmpty()) {
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "グループIDを指定してください");
    }
    List<Long> uniqueGroupIds = new ArrayList<>(new LinkedHashSet<>(groupIds));
    if (uniqueGroupIds.stream().anyMatch(Objects::isNull)) {
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "グループIDを正しく指定してください");
    }
    Map<Long, Group> groupsById = new LinkedHashMap<>();
    for (Long groupId : uniqueGroupIds) {
      Group group = groupMapper.findById(groupId);
      if (group == null) {
        throw new ResponseStatusException(HttpStatus.NOT_FOUND, "グループが見つかりません");
      }
      groupsById.put(groupId, group);
    }
    User currentUser = null;
    for (Long groupId : uniqueGroupIds) {
      currentUser = requireMembership(groupId, user);
    }
    User authenticatedUser = currentUser;
    List<Task> tasks = filterAndSortTasks(taskMapper.findAllByGroupIds(uniqueGroupIds),
        status, assignee, deadlineFilter, sort);
    tasks.forEach(task -> task.setCanDelete(
        canDelete(task, groupsById.get(task.getGroupId()), authenticatedUser)));
    return tasks;
  }

  @GetMapping("/assignees")
  public List<String> assignees(@AuthenticationPrincipal UserDetails userDetails) {
    if (userDetails == null) {
      throw new ResponseStatusException(HttpStatus.UNAUTHORIZED);
    }
    User currentUser = userMapper.findByUsername(userDetails.getUsername());
    if (currentUser == null) {
      throw new ResponseStatusException(HttpStatus.UNAUTHORIZED);
    }
    return taskMapper.findDistinctAssigneesByUserId(currentUser.getId());
  }

  private List<Task> filterAndSortTasks(List<Task> tasks, String status, String assignee,
      String deadlineFilter, String sort) {
    LocalDateTime now = LocalDateTime.now();
    List<Task> filteredTasks = tasks.stream()
        .filter(task -> status == null || status.isBlank() || status.equals(task.getStatus()))
        .filter(task -> assignee == null || assignee.isBlank() || assignee.equals(task.getAssignee()))
        .filter(task -> switch (deadlineFilter == null ? "" : deadlineFilter) {
          case "hasDeadline" -> task.getEndAt() != null;
          case "noDeadline" -> task.getEndAt() == null;
          case "overdue" -> task.getEndAt() != null && task.getEndAt().isBefore(now);
          default -> true;
        })
        .toList();
    if ("endAtAsc".equals(sort)) {
      return filteredTasks.stream()
          .sorted(Comparator.comparing(Task::getEndAt, Comparator.nullsLast(Comparator.naturalOrder())))
          .toList();
    }
    if ("endAtDesc".equals(sort)) {
      return filteredTasks.stream()
          .sorted(Comparator.comparing(Task::getEndAt, Comparator.nullsLast(Comparator.reverseOrder())))
          .toList();
    }
    return filteredTasks;
  }

  @GetMapping("/csrf")
  public Map<String, String> csrfToken(CsrfToken csrfToken) {
    return Map.of("token", csrfToken.getToken());
  }

  @GetMapping("/current-user")
  public Map<String, String> currentUser(@AuthenticationPrincipal UserDetails user) {
    return Map.of("username", user.getUsername());
  }

  @PostMapping
  @ResponseStatus(HttpStatus.CREATED)
  @Transactional
  public Task create(@RequestBody Task task, @AuthenticationPrincipal UserDetails user) {
    User currentUser = requireMembership(task.getGroupId(), user);
    normalizeTaskDateTime(task);
    task.setCreator(user.getUsername());
    taskMapper.insert(task);
    Group group = groupMapper.findById(task.getGroupId());
    groupActivityLogMapper.insert(createTaskActivityLog(group, currentUser,
        "CREATE", task, null, null, taskDetailsJson(task)));
    return task;
  }

  @PutMapping("/{id}")
  @Transactional
  public Task update(@PathVariable("id") Long id, @RequestBody Task task,
      @AuthenticationPrincipal UserDetails user) {
    User currentUser = requireMembership(task.getGroupId(), user);
    normalizeTaskDateTime(task);
    task.setId(id);
    Task before = taskMapper.findById(id);
    if (before == null) {
      throw new ResponseStatusException(HttpStatus.NOT_FOUND);
    }
    if (taskMapper.update(task) == 0) {
      throw new ResponseStatusException(HttpStatus.NOT_FOUND);
    }
    Task after = taskMapper.findById(id);
    recordTaskChanges(before, after, currentUser);
    return after;
  }

  @PatchMapping("/{id}/status")
  @Transactional
  public Task updateStatus(@PathVariable("id") Long id,
      @RequestBody Map<String, String> body,
      @AuthenticationPrincipal UserDetails user) {
    Task task = taskMapper.findById(id);
    if (task == null) {
      throw new ResponseStatusException(HttpStatus.NOT_FOUND);
    }

    String status = body == null ? null : body.get("status");
    if (status == null || !List.of("未着手", "進行中", "完了").contains(status)) {
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "不正な状態です");
    }

    User currentUser = requireMembership(task.getGroupId(), user);
    if (!Objects.equals(task.getAssignee(), currentUser.getUsername())) {
      throw new ResponseStatusException(HttpStatus.FORBIDDEN);
    }

    String beforeStatus = task.getStatus();
    if (taskMapper.updateStatus(id, status) == 0) {
      throw new ResponseStatusException(HttpStatus.NOT_FOUND);
    }
    if (!Objects.equals(beforeStatus, status)) {
      Task after = taskMapper.findById(id);
      Group group = groupMapper.findById(task.getGroupId());
      groupActivityLogMapper.insert(createTaskActivityLog(group, currentUser,
          "UPDATE", after, beforeStatus, status, "{\"field\":\"status\"}"));
    }
    return taskMapper.findById(id);
  }

  private void normalizeTaskDateTime(Task task) {
    LocalDateTime startAt = task.getStartAt();
    LocalDateTime endAt = task.getEndAt();

    if (startAt == null && endAt == null) {
      return;
    }
    if (startAt == null) {
      task.setStartAt(LocalDateTime.now());
      startAt = task.getStartAt();
    }
    if (endAt == null) {
      return;
    }
    if (endAt.isBefore(startAt)) {
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "終了日時は開始日時以降にしてください");
    }
  }

  private User requireMembership(Long groupId, UserDetails userDetails) {
    if (groupId == null || userDetails == null) {
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "グループが必要です");
    }
    User user = userMapper.findByUsername(userDetails.getUsername());
    if (user == null || !groupMapper.isMember(groupId, user.getId())) {
      throw new ResponseStatusException(HttpStatus.FORBIDDEN, "グループに所属していません");
    }
    return user;
  }

  private boolean canDelete(Task task, Group group, User user) {
    return user.getUsername().equals(task.getCreator())
        || user.getId().equals(group.getAdminUserId());
  }

  @DeleteMapping("/{id}")
  @ResponseStatus(HttpStatus.NO_CONTENT)
  @Transactional
  public void delete(@PathVariable("id") Long id, @AuthenticationPrincipal UserDetails user) {
    Task task = taskMapper.findById(id);
    if (task == null) {
      throw new ResponseStatusException(HttpStatus.NOT_FOUND);
    }
    User currentUser = requireMembership(task.getGroupId(), user);
    Group group = groupMapper.findById(task.getGroupId());
    if (!canDelete(task, group, currentUser)) {
      throw new ResponseStatusException(HttpStatus.FORBIDDEN);
    }
    if (taskMapper.deleteById(id, task.getGroupId()) == 0) {
      throw new ResponseStatusException(HttpStatus.NOT_FOUND);
    }
    groupActivityLogMapper.insert(createTaskActivityLog(group, currentUser,
        "DELETE", task, taskDetailsJson(task), null, null));
  }

  private void recordTaskChanges(Task before, Task after, User currentUser) {
    Group group = groupMapper.findById(after.getGroupId());
    recordTaskChange(group, after, currentUser, "content", before.getContent(), after.getContent());
    recordTaskChange(group, after, currentUser, "assignee", before.getAssignee(), after.getAssignee());
    recordTaskChange(group, after, currentUser, "status", before.getStatus(), after.getStatus());
    recordTaskChange(group, after, currentUser, "startAt",
        formatDateTime(before.getStartAt()), formatDateTime(after.getStartAt()));
    recordTaskChange(group, after, currentUser, "endAt",
        formatDateTime(before.getEndAt()), formatDateTime(after.getEndAt()));
  }

  private void recordTaskChange(Group group, Task after, User currentUser, String field,
      String beforeValue, String afterValue) {
    if (Objects.equals(beforeValue, afterValue)) {
      return;
    }
    groupActivityLogMapper.insert(createTaskActivityLog(group, currentUser,
        "UPDATE", after, beforeValue, afterValue,
        "{\"field\":\"" + escapeJson(field) + "\"}"));
  }

  private GroupActivityLog createTaskActivityLog(Group group, User operator,
      String actionType, Task task, String beforeValue, String afterValue, String detailsJson) {
    GroupActivityLog log = new GroupActivityLog();
    log.setGroupId(group.getId());
    log.setOperatedAt(LocalDateTime.now());
    log.setOperatorName(operator.getUsername());
    log.setActionType(actionType);
    log.setTargetType("TASK");
    log.setTargetIdentifier(task.getId().toString());
    log.setTargetDisplayName(truncateDisplayName(task.getContent()));
    log.setBeforeValue(beforeValue);
    log.setAfterValue(afterValue);
    log.setDetailsJson(detailsJson);
    return log;
  }

  private String truncateDisplayName(String content) {
    if (content == null) {
      return null;
    }
    return content.length() <= 255 ? content : content.substring(0, 255);
  }

  private String taskDetailsJson(Task task) {
    return "{\"content\":" + jsonStringValue(task.getContent())
        + ",\"assignee\":" + jsonStringValue(task.getAssignee())
        + ",\"status\":" + jsonStringValue(task.getStatus())
        + ",\"startAt\":" + jsonStringValue(formatDateTime(task.getStartAt()))
        + ",\"endAt\":" + jsonStringValue(formatDateTime(task.getEndAt())) + "}";
  }

  private String jsonStringValue(String value) {
    return value == null ? "null" : "\"" + escapeJson(value) + "\"";
  }

  private String formatDateTime(LocalDateTime value) {
    return value == null ? null : value.toString();
  }

  private String escapeJson(String value) {
    if (value == null) {
      return "";
    }
    return value.replace("\\", "\\\\")
        .replace("\"", "\\\"")
        .replace("\n", "\\n")
        .replace("\r", "\\r");
  }
}
