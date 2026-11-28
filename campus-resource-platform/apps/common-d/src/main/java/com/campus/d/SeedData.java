package com.campus.d;

import com.campus.shared.DomainException;
import java.util.*;
import org.springframework.boot.CommandLineRunner;
import org.springframework.core.env.Environment;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
public class SeedData implements CommandLineRunner {
  private final DirectoryService service;
  private final RoomRepository rooms;
  private final SeatRepository seats;
  private final PolicyRepository policies;
  private final Environment env;

  public SeedData(
      DirectoryService service,
      RoomRepository rooms,
      SeatRepository seats,
      PolicyRepository policies,
      Environment env) {
    this.service = service;
    this.rooms = rooms;
    this.seats = seats;
    this.policies = policies;
    this.env = env;
  }

  @Override
  @Transactional
  public void run(String... args) {
    Map<String, String> definitions = new LinkedHashMap<>();
    definitions.put(
        "STUDENT", "seat:read,reservation:create,room:apply,repair:create,repair:accept");
    definitions.put("APPROVER1", "seat:read,approval:level1");
    definitions.put("APPROVER2", "seat:read,approval:level2");
    definitions.put("DISPATCHER", "seat:read,repair:assign");
    definitions.put("TECHNICIAN", "seat:read,repair:work");
    definitions.put("OPERATOR", "seat:read,stats:read");
    definitions.put("ADMIN", String.join(",", DirectoryService.PERMISSIONS));
    definitions.forEach(
        (id, permissions) -> {
          if (!service.roles().existsById(id)) {
            var role = new Role();
            role.id = id;
            role.label =
                switch (id) {
                  case "STUDENT" -> "学生";
                  case "APPROVER1" -> "院系审批人";
                  case "APPROVER2" -> "空间审批人";
                  case "DISPATCHER" -> "物业调度";
                  case "TECHNICIAN" -> "维修人员";
                  case "OPERATOR" -> "运营管理员";
                  default -> "系统管理员";
                };
            role.permissions = permissions;
            service.roles().save(role);
          }
        });
    if (!policies.existsById(1L)) {
      var p = new Policy();
      p.id = 1L;
      p.maxHours = 4;
      p.approvalHours = 24;
      p.repairHours = 24;
      policies.save(p);
    }
    if (service.users().count() != 0) return;
    boolean demo = env.getProperty("campus.demo-seed", Boolean.class, true);
    if (!demo) {
      String password = env.getProperty("BOOTSTRAP_ADMIN_PASSWORD", "");
      DomainException.check(
          password.length() >= 12, 500, "首次生产启动请提供至少 12 字符的 BOOTSTRAP_ADMIN_PASSWORD");
      add(
          env.getProperty("BOOTSTRAP_ADMIN_USERNAME", "admin"),
          "系统管理员",
          "计算机学院",
          "ADMIN",
          password);
      return;
    }
    DomainException.check(
        !Arrays.asList(env.getActiveProfiles()).contains("prod"),
        500,
        "生产环境禁止演示种子，请设置 DEMO_SEED=false");
    String password = env.getRequiredProperty("campus.demo-password");
    add("student", "陈同学", "计算机学院", "STUDENT", password);
    add("student2", "林同学", "管理学院", "STUDENT", password);
    add("approver1", "院系审批人", "计算机学院", "APPROVER1", password);
    add("approver2", "空间审批人", "计算机学院", "APPROVER2", password);
    add("dispatcher", "物业调度员", "计算机学院", "DISPATCHER", password);
    add("technician", "维修工程师", "计算机学院", "TECHNICIAN", password);
    add("operator", "运营管理员", "计算机学院", "OPERATOR", password);
    add("admin", "系统管理员", "计算机学院", "ADMIN", password);
    for (int i = 1; i <= 3; i++) {
      var room = new Room();
      room.name = i == 1 ? "光华楼 101" : i == 2 ? "计算机学院 201" : "图书馆 A301";
      room.building = i == 3 ? "图书馆" : "光华楼";
      room.department = i == 2 ? "计算机学院" : "";
      room.opensAt = "08:00";
      room.closesAt = "22:00";
      room.active = true;
      rooms.saveAndFlush(room);
      for (int j = 1; j <= 12; j++) {
        var seat = new Seat();
        seat.roomId = room.id;
        seat.code = String.format("S%02d", j);
        seat.socket = j % 3 == 0 ? "RAIL" : j % 2 == 0 ? "FIXED" : "NONE";
        seat.active = true;
        seats.save(seat);
      }
    }
  }

  private void add(String username, String name, String department, String roles, String password) {
    var u = new CampusUser();
    u.username = username;
    u.name = name;
    u.department = department;
    u.email = username + "@example.test";
    u.roles = roles;
    u.passwordHash = service.passwords().encode(password);
    u.active = true;
    u.tokenVersion = 1;
    service.users().save(u);
  }
}
