package com.campus.shared;

import org.springframework.security.core.context.SecurityContextHolder;

public final class Auth {
  private Auth() {}

  public static Identity user() {
    var authentication = SecurityContextHolder.getContext().getAuthentication();
    if (authentication == null || !(authentication.getPrincipal() instanceof Identity identity))
      throw new DomainException(401, "请先登录");
    return identity;
  }

  public static Identity require(String permission) {
    var identity = user();
    DomainException.check(identity.can(permission), 403, "没有执行此操作的权限：" + permission);
    return identity;
  }

  public static String service() {
    var name = SecurityContextHolder.getContext().getAuthentication().getName();
    DomainException.check(name.startsWith("service:"), 403, "仅允许内部服务调用");
    return name.substring(8);
  }
}
