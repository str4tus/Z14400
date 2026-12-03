package oit.is.team8.z14400.controller;

import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.stereotype.Controller;
import org.springframework.ui.ModelMap;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.server.ResponseStatusException;

import oit.is.team8.z14400.model.Group;
import oit.is.team8.z14400.model.GroupMapper;
import oit.is.team8.z14400.model.User;
import oit.is.team8.z14400.model.UserMapper;

@Controller
public class GroupPageController {

  private final GroupMapper groupMapper;
  private final UserMapper userMapper;

  public GroupPageController(GroupMapper groupMapper, UserMapper userMapper) {
    this.groupMapper = groupMapper;
    this.userMapper = userMapper;
  }

  @GetMapping("/groups/{id}")
  public String groupPage(@PathVariable Long id,
      @AuthenticationPrincipal UserDetails userDetails,
      ModelMap model) {
    User user = requireUser(userDetails);
    Group group = groupMapper.findById(id);
    if (group == null) {
      throw new ResponseStatusException(HttpStatus.NOT_FOUND, "グループが見つかりません");
    }
    if (!groupMapper.isMember(group.getId(), user.getId())) {
      // 次週Issueで /home リダイレクトとエラー表示へ拡張するため暫定的に403を返す
      throw new ResponseStatusException(HttpStatus.FORBIDDEN, "グループに所属していません");
    }

    model.addAttribute("group", group);
    model.addAttribute("canDissolve", user.getId().equals(group.getAdminUserId()));
    return "group";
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
