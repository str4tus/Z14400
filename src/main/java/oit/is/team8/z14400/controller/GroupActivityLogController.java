package oit.is.team8.z14400.controller;

import java.time.LocalDateTime;
import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import oit.is.team8.z14400.model.Group;
import oit.is.team8.z14400.model.GroupActivityLog;
import oit.is.team8.z14400.model.GroupActivityLogMapper;
import oit.is.team8.z14400.model.GroupMapper;
import oit.is.team8.z14400.model.User;
import oit.is.team8.z14400.model.UserMapper;

@RestController
@RequestMapping("/api/groups/{groupId}/activity-logs")
public class GroupActivityLogController {

  private final GroupMapper groupMapper;
  private final GroupActivityLogMapper groupActivityLogMapper;
  private final UserMapper userMapper;

  public GroupActivityLogController(GroupMapper groupMapper,
      GroupActivityLogMapper groupActivityLogMapper, UserMapper userMapper) {
    this.groupMapper = groupMapper;
    this.groupActivityLogMapper = groupActivityLogMapper;
    this.userMapper = userMapper;
  }

  @GetMapping
  public List<GroupActivityLog> list(@PathVariable Long groupId,
      @AuthenticationPrincipal UserDetails userDetails) {
    User user = requireUser(userDetails);
    Group group = groupMapper.findById(groupId);
    if (group == null) {
      throw new ResponseStatusException(HttpStatus.NOT_FOUND);
    }
    if (!groupMapper.isMember(groupId, user.getId())
        || !group.getAdminUserId().equals(user.getId())) {
      throw new ResponseStatusException(HttpStatus.FORBIDDEN);
    }

    return groupActivityLogMapper.findByGroupIdSince(groupId, LocalDateTime.now().minusDays(30));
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
}
