package com.campus.shared;

import java.util.*;
import org.springframework.stereotype.Component;

@Component
public class DirectoryClient {
  public record Room(
      long id,
      String name,
      String building,
      String department,
      String opensAt,
      String closesAt,
      boolean active) {}

  public record Seat(long id, long roomId, String code, String socket, boolean active) {}

  public record User(
      long id,
      String username,
      String name,
      String department,
      Set<String> roles,
      boolean active,
      boolean canRepair) {}

  public record Policy(int maxHours, int approvalHours, int repairHours) {}

  private final ServiceHttp http;

  public DirectoryClient(ServiceHttp http) {
    this.http = http;
  }

  public List<Room> rooms() {
    return Arrays.asList(http.get("d", "/internal/rooms", Room[].class));
  }

  public Room room(long id) {
    return rooms().stream()
        .filter(r -> r.id() == id)
        .findFirst()
        .orElseThrow(() -> new DomainException(404, "教室不存在"));
  }

  public List<Seat> seats() {
    return Arrays.asList(http.get("d", "/internal/seats", Seat[].class));
  }

  public Seat seat(long id) {
    return seats().stream()
        .filter(s -> s.id() == id)
        .findFirst()
        .orElseThrow(() -> new DomainException(404, "座位不存在"));
  }

  public List<User> users() {
    return Arrays.asList(http.get("d", "/internal/users", User[].class));
  }

  public Policy policy() {
    return http.get("d", "/internal/policy", Policy.class);
  }

  public static boolean allowed(Room r, String department) {
    return r.active()
        && (r.department() == null
            || r.department().isBlank()
            || r.department().equals(department));
  }
}
