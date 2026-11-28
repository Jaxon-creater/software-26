package com.campus.shared;

import java.util.Set;

public record Identity(
    long id,
    String username,
    String name,
    String department,
    Set<String> roles,
    Set<String> permissions,
    long version) {
  public boolean can(String permission) {
    return permissions.contains("*") || permissions.contains(permission);
  }
}
