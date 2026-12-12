package com.campus.d;

import com.campus.shared.*;
import java.util.*;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class DirectoryService implements IdentityVerifier {
  public static final Set<String> PERMISSIONS =
      Set.of(
          "seat:read",
          "reservation:create",
          "reservation:manage",
          "room:apply",
          "approval:level1",
          "approval:level2",
          "repair:create",
          "repair:assign",
          "repair:work",
          "repair:accept",
          "room:manage",
          "user:manage",
          "role:manage",
          "stats:read",
          "audit:read",
          "checkin:display",
          "config:manage");
  final CampusUserRepository users;
  final RoleRepository roles;
  final JwtTokens tokens;
  final BCryptPasswordEncoder passwords = new BCryptPasswordEncoder();

  public DirectoryService(CampusUserRepository users, RoleRepository roles, JwtTokens tokens) {
    this.users = users;
    this.roles = roles;
    this.tokens = tokens;
  }

  public Identity identity(CampusUser user) {
    Set<String> roleNames = new HashSet<>(Arrays.asList(user.roles.split(","))),
        permissions = new HashSet<>();
    for (String key : roleNames)
      roles
          .findById(key)
          .ifPresent(r -> permissions.addAll(Arrays.asList(r.permissions.split(","))));
    return new Identity(
        user.id,
        user.username,
        user.name,
        user.department,
        roleNames,
        permissions,
        user.tokenVersion);
  }

  public CampusUser find(long id) {
    return users.findById(id).orElseThrow(() -> new DomainException(404, "用户不存在"));
  }

  public String login(String username, String password) {
    var u = users.findAll().stream().filter(x -> x.username.equals(username)).findFirst();
    DomainException.check(
        u.isPresent() && u.get().active && passwords.matches(password, u.get().passwordHash),
        401,
        "用户名或密码错误");
    return tokens.issue(identity(u.get()));
  }

  @Override
  public Identity verify(String token) {
    var claims = tokens.parse(token);
    try {
      var user = find(Long.parseLong(claims.getSubject()));
      DomainException.check(
          user.active && user.tokenVersion == claims.getLongClaim("version"),
          401,
          "权限已变更或登录已失效，请重新登录");
      return identity(user);
    } catch (java.text.ParseException e) {
      throw new DomainException(401, "无效令牌");
    }
  }

  public DirectoryClient.User directoryUser(CampusUser u) {
    var identity = identity(u);
    return new DirectoryClient.User(
        u.id,
        u.username,
        u.name,
        u.department,
        identity.roles(),
        u.active,
        identity.can("repair:work"));
  }

  public Map<String, Object> userView(CampusUser u) {
    var entry = directoryUser(u);
    var map = new LinkedHashMap<String, Object>();
    map.put("id", u.id);
    map.put("username", u.username);
    map.put("name", u.name);
    map.put("department", u.department);
    map.put("email", u.email);
    map.put("active", u.active);
    map.put("roles", entry.roles());
    map.put("canRepair", entry.canRepair());
    return map;
  }

  @Transactional
  public void logout() {
    var u = find(Auth.user().id());
    u.tokenVersion++;
    users.save(u);
  }

  public CampusUserRepository users() {
    return users;
  }

  public RoleRepository roles() {
    return roles;
  }

  public BCryptPasswordEncoder passwords() {
    return passwords;
  }
}
