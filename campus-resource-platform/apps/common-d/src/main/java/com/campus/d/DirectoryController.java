package com.campus.d;

import com.campus.shared.*;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.time.*;
import java.util.*;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

@RestController
public class DirectoryController {
  private final DirectoryService service;
  private final RoomRepository rooms;
  private final SeatRepository seats;
  private final PolicyRepository policies;
  private final NotificationRepository notices;
  private final AuditRepository audits;
  private final Clock clock;
  private final Outbox outbox;
  private final ServiceHttp http;

  public DirectoryController(
      DirectoryService service,
      RoomRepository rooms,
      SeatRepository seats,
      PolicyRepository policies,
      NotificationRepository notices,
      AuditRepository audits,
      Clock clock,
      Outbox outbox,
      ServiceHttp http) {
    this.service = service;
    this.rooms = rooms;
    this.seats = seats;
    this.policies = policies;
    this.notices = notices;
    this.audits = audits;
    this.clock = clock;
    this.outbox = outbox;
    this.http = http;
  }

  public record Login(
      @NotBlank @Size(max = 100) String username, @NotBlank @Size(max = 200) String password) {}

  @PostMapping("/api/auth/login")
  public Map<String, Object> login(@Valid @RequestBody Login req) {
    String token = service.login(req.username(), req.password());
    return Map.of("token", token, "user", service.verify(token));
  }

  @GetMapping("/api/auth/me")
  public Identity me() {
    return Auth.user();
  }

  @PostMapping("/api/auth/logout")
  public Map<String, Boolean> logout() {
    service.logout();
    return Map.of("ok", true);
  }

  @PostMapping("/internal/auth/verify")
  public Identity verify(@RequestBody Map<String, String> req) {
    return service.verify(req.get("token"));
  }

  @GetMapping({"/api/rooms", "/internal/rooms"})
  public List<Room> rooms() {
    return rooms.findAll().stream().sorted(Comparator.comparing(r -> r.id)).toList();
  }

  @GetMapping({"/api/seats", "/internal/seats"})
  public List<Seat> seats() {
    return seats.findAll().stream().sorted(Comparator.comparing(s -> s.id)).toList();
  }

  @GetMapping({"/api/policy", "/internal/policy"})
  public Policy policy() {
    return policies.findById(1L).orElseThrow();
  }

  @GetMapping("/internal/users")
  public List<DirectoryClient.User> directoryUsers() {
    return service.users().findAll().stream()
        .map(
            u ->
                new DirectoryClient.User(
                    u.id, u.username, u.name, u.department, service.identity(u).roles(), u.active))
        .toList();
  }

  @GetMapping("/api/users")
  public List<Map<String, Object>> users() {
    var u = Auth.user();
    DomainException.check(u.can("user:manage") || u.can("repair:assign"), 403, "无权查看用户列表");
    return service.users().findAll().stream().map(service::userView).toList();
  }

  @GetMapping("/api/roles")
  public List<Role> roles() {
    Auth.require("role:manage");
    return service.roles().findAll();
  }

  @GetMapping("/api/permissions")
  public Set<String> permissions() {
    Auth.require("role:manage");
    return DirectoryService.PERMISSIONS;
  }

  public record RoleInput(
      @NotBlank @Pattern(regexp = "[A-Z][A-Z0-9_]{1,39}") String id,
      @NotBlank @Size(max = 80) String label,
      @NotEmpty Set<String> permissions) {}

  @PostMapping("/api/roles")
  @Transactional
  public Role role(@Valid @RequestBody RoleInput req) {
    var actor = Auth.require("role:manage");
    DomainException.check(
        DirectoryService.PERMISSIONS.containsAll(req.permissions()), 400, "包含未知权限");
    DomainException.check(!req.id().equals("ADMIN"), 400, "保留管理员角色不可修改");
    var role = new Role();
    role.id = req.id();
    role.label = req.label();
    role.permissions = String.join(",", req.permissions());
    service.roles().save(role);
    for (var u : service.users().findAll())
      if (Arrays.asList(u.roles.split(",")).contains(req.id())) {
        u.tokenVersion++;
        service.users().save(u);
      }
    outbox.audit(UUID.randomUUID().toString(), "ROLE_UPDATE", role.id, role.label, actor.id());
    return role;
  }

  public record UserInput(
      @NotBlank @Pattern(regexp = "[A-Za-z0-9_]{3,40}") String username,
      @NotBlank @Size(max = 80) String name,
      @NotBlank @Size(max = 80) String department,
      @Email String email,
      @NotEmpty Set<String> roles,
      @Size(min = 8, max = 100) String password,
      boolean active) {}

  @PostMapping("/api/users")
  @Transactional
  public Map<String, Object> createUser(@Valid @RequestBody UserInput req) {
    Auth.require("user:manage");
    DomainException.check(req.password() != null, 400, "创建用户必须提供密码");
    var u = new CampusUser();
    u.username = req.username();
    u.tokenVersion = 1;
    applyUser(u, req);
    return service.userView(service.users().save(u));
  }

  @PutMapping("/api/users/{id}")
  @Transactional
  public Map<String, Object> updateUser(@PathVariable long id, @Valid @RequestBody UserInput req) {
    var actor = Auth.require("user:manage");
    DomainException.check(actor.id() != id, 400, "请由另一管理员修改当前账号，避免锁定自己");
    var u = service.find(id);
    applyUser(u, req);
    u.tokenVersion++;
    return service.userView(service.users().save(u));
  }

  private void applyUser(CampusUser u, UserInput req) {
    DomainException.check(
        service.roles().findAllById(req.roles()).size() == req.roles().size(), 400, "角色不存在");
    u.username = req.username();
    u.name = req.name();
    u.department = req.department();
    u.email = req.email();
    u.roles = String.join(",", req.roles());
    u.active = req.active();
    if (req.password() != null && !req.password().isBlank())
      u.passwordHash = service.passwords().encode(req.password());
  }

  public record RoomInput(
      @NotBlank @Size(max = 100) String name,
      @NotBlank @Size(max = 100) String building,
      @Size(max = 100) String department,
      @NotBlank String opensAt,
      @NotBlank String closesAt,
      boolean active) {}

  @PostMapping("/api/rooms")
  public Room createRoom(@Valid @RequestBody RoomInput req) {
    Auth.require("room:manage");
    return saveRoom(new Room(), req);
  }

  @PutMapping("/api/rooms/{id}")
  public Room updateRoom(@PathVariable long id, @Valid @RequestBody RoomInput req) {
    Auth.require("room:manage");
    ensureUnused(id);
    return saveRoom(rooms.findById(id).orElseThrow(() -> new DomainException(404, "教室不存在")), req);
  }

  private void ensureUnused(long roomId) {
    var result = http.get("m1", "/internal/rooms/" + roomId + "/usage", Map.class);
    DomainException.check(
        Boolean.FALSE.equals(result.get("inUse")), 409, "存在未结束预约/整室占用/维修限制，暂不能修改资源配置");
  }

  private Room saveRoom(Room r, RoomInput req) {
    var a = LocalTime.parse(req.opensAt());
    var b = LocalTime.parse(req.closesAt());
    DomainException.check(a.isBefore(b), 400, "开放时间必须早于关闭时间");
    r.name = req.name();
    r.building = req.building();
    r.department = req.department();
    r.opensAt = a.toString();
    r.closesAt = b.toString();
    r.active = req.active();
    return rooms.save(r);
  }

  public record SeatInput(
      @Positive long roomId,
      @NotBlank @Size(max = 40) String code,
      @Pattern(regexp = "NONE|FIXED|RAIL") String socket,
      boolean active) {}

  @PostMapping("/api/seats")
  public Seat createSeat(@Valid @RequestBody SeatInput req) {
    Auth.require("room:manage");
    return saveSeat(new Seat(), req);
  }

  @PutMapping("/api/seats/{id}")
  public Seat updateSeat(@PathVariable long id, @Valid @RequestBody SeatInput req) {
    Auth.require("room:manage");
    var s = seats.findById(id).orElseThrow(() -> new DomainException(404, "座位不存在"));
    ensureUnused(s.roomId);
    return saveSeat(s, req);
  }

  private Seat saveSeat(Seat s, SeatInput req) {
    DomainException.check(rooms.existsById(req.roomId()), 404, "教室不存在");
    s.roomId = req.roomId();
    s.code = req.code();
    s.socket = req.socket();
    s.active = req.active();
    return seats.save(s);
  }

  public record PolicyInput(
      @Min(1) @Max(12) int maxHours,
      @Min(1) @Max(168) int approvalHours,
      @Min(1) @Max(720) int repairHours) {}

  @PutMapping("/api/policy")
  public Policy updatePolicy(@Valid @RequestBody PolicyInput req) {
    Auth.require("config:manage");
    var p = policy();
    p.maxHours = req.maxHours();
    p.approvalHours = req.approvalHours();
    p.repairHours = req.repairHours();
    return policies.save(p);
  }

  @GetMapping("/api/notifications")
  public List<Notification> notices() {
    long id = Auth.user().id();
    return notices.findAll().stream()
        .filter(n -> n.userId == id)
        .sorted(Comparator.comparing((Notification n) -> n.createdAt).reversed())
        .limit(200)
        .toList();
  }

  @PostMapping("/api/notifications/{id}/read")
  public Notification read(@PathVariable String id) {
    var n = notices.findById(id).orElseThrow(() -> new DomainException(404, "通知不存在"));
    DomainException.check(n.userId == Auth.user().id(), 403, "不能读取他人通知");
    n.readAt = clock.instant();
    return notices.save(n);
  }

  @GetMapping("/api/audits")
  public List<Audit> audits() {
    Auth.require("audit:read");
    return audits.findAll().stream()
        .sorted(Comparator.comparing((Audit a) -> a.createdAt).reversed())
        .limit(300)
        .toList();
  }

  public record NoticeInput(
      long userId,
      @NotBlank String key,
      @NotBlank @Size(max = 200) String title,
      @NotBlank @Size(max = 3500) String message) {}

  @PostMapping("/internal/notifications")
  public Map<String, Object> notify(@Valid @RequestBody NoticeInput req) {
    service.find(req.userId());
    String id =
        UUID.nameUUIDFromBytes(req.key().getBytes(java.nio.charset.StandardCharsets.UTF_8))
            .toString();
    if (!notices.existsById(id)) {
      var n = new Notification();
      n.id = id;
      n.eventKey = req.key();
      n.userId = req.userId();
      n.title = req.title();
      n.message = req.message();
      n.createdAt = clock.instant();
      n.mailStatus = "PENDING";
      notices.save(n);
    }
    return Map.of("id", id);
  }

  public record AuditInput(
      String key,
      long actorId,
      @NotBlank String action,
      @NotBlank String objectId,
      @NotBlank @Size(max = 3500) String detail) {}

  @PostMapping("/internal/audits")
  public Map<String, Object> audit(@Valid @RequestBody AuditInput req) {
    String id =
        req.key() == null
            ? UUID.randomUUID().toString()
            : UUID.nameUUIDFromBytes(req.key().getBytes(java.nio.charset.StandardCharsets.UTF_8))
                .toString();
    if (!audits.existsById(id)) {
      var a = new Audit();
      a.id = id;
      a.actorId = req.actorId();
      a.source = Auth.service();
      a.action = req.action();
      a.objectId = req.objectId();
      a.detail = req.detail();
      a.createdAt = clock.instant();
      audits.save(a);
    }
    return Map.of("id", id);
  }
}
