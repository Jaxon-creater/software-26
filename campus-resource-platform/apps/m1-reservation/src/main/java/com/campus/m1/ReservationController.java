package com.campus.m1;

import com.campus.shared.*;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.time.*;
import java.util.*;
import org.springframework.web.bind.annotation.*;


@RestController
public class ReservationController {
  private final ReservationService service;
  private final DirectoryClient directory;

  public ReservationController(ReservationService service, DirectoryClient directory) {
    this.service = service;
    this.directory = directory;
  }

  @GetMapping("/api/m1/seats/available")
  public List<Map<String, Object>> available(
      @RequestParam Instant start,
      @RequestParam Instant end,
      @RequestParam(required = false) Long roomId,
      @RequestParam(defaultValue = "") String socket) {
    var user = Auth.require("seat:read");
    ReservationService.validateHours(start, end, directory.policy().maxHours());
    DomainException.check(start.isAfter(service.clock().instant()), 400, "请选择将来的时间");
    var rooms = directory.rooms();
    var result = new ArrayList<Map<String, Object>>();
    for (var seat : directory.seats()) {
      var room = rooms.stream().filter(r -> r.id() == seat.roomId()).findFirst().orElse(null);
      if (room == null
          || !DirectoryClient.allowed(room, user.department())
          || !seat.active()
          || (roomId != null && roomId != room.id())
          || (!socket.isBlank() && !socket.equals(seat.socket()))) continue;
      try {
        service.validateRoom(room, start, end, user.department());
      } catch (DomainException e) {
        continue;
      }
      if (service.free(room.id(), seat.id(), start, end))
        result.add(
            Map.of(
                "id",
                seat.id(),
                "roomId",
                room.id(),
                "roomName",
                room.name(),
                "building",
                room.building(),
                "code",
                seat.code(),
                "socket",
                seat.socket()));
    }
    return result;
  }

  public record Reserve(
      @Positive long seatId, @NotNull Instant startsAt, @NotNull Instant endsAt) {}

  @PostMapping("/api/m1/reservations")
  public Reservation reserve(@Valid @RequestBody Reserve req) {
    return service.create(req.seatId(), req.startsAt(), req.endsAt());
  }

  @GetMapping("/api/m1/reservations")
  public List<Reservation> mine(@RequestParam(defaultValue = "false") boolean all) {
    var u = Auth.user();
    if (all) Auth.require("reservation:manage");
    return (all
            ? service.reservations().findAll()
            : service.reservations().findByUserIdOrderByCreatedAtDesc(u.id()))
        .stream().sorted(Comparator.comparing((Reservation r) -> r.createdAt).reversed()).toList();
  }

  @PostMapping("/api/m1/reservations/{id}/cancel")
  public Reservation cancel(@PathVariable String id) {
    return service.cancel(id);
  }

  public record Checkin(@NotBlank String code) {}

  @PostMapping("/api/m1/reservations/{id}/check-in")
  public Reservation checkin(@PathVariable String id, @Valid @RequestBody Checkin req) {
    return service.checkin(id, req.code());
  }

  @GetMapping("/api/m1/check-in-code")
  public Map<String, Object> code(@RequestParam long roomId) {
    Auth.require("checkin:display");
    directory.room(roomId);
    return Map.of(
        "roomId",
        roomId,
        "code",
        service.code(roomId),
        "date",
        LocalDate.now(service.clock().withZone(ReservationService.ZONE)).toString());
  }

  @GetMapping("/api/m1/events")
  public List<AvailabilityEvent> events() {
    Auth.require("audit:read");
    return service.events().findAll().stream()
        .sorted(Comparator.comparing((AvailabilityEvent e) -> e.createdAt).reversed())
        .limit(300)
        .toList();
  }

  @GetMapping("/api/m1/blocks")
  public List<RoomBlock> blocks() {
    Auth.require("audit:read");
    return service.blocks().findAll();
  }

  @GetMapping("/api/m1/stats")
  public Map<String, Object> stats() {
    Auth.require("stats:read");
    var all = service.reservations().findAll();
    Map<String, Long> states = new LinkedHashMap<>();
    for (String s : List.of("BOOKED", "CHECKED_IN", "COMPLETED", "CANCELLED", "NO_SHOW"))
      states.put(s, all.stream().filter(r -> s.equals(r.status)).count());
    return Map.of(
        "total",
        all.size(),
        "states",
        states,
        "activeBlocks",
        service.blocks().findAll().stream().filter(b -> b.active).count(),
        "byRoom",
        directory.rooms().stream()
            .map(
                r ->
                    Map.of(
                        "room",
                        r.name(),
                        "reservations",
                        all.stream().filter(x -> x.roomId == r.id()).count()))
            .toList());
  }

  @GetMapping("/api/m1/dashboard")
  public Map<String, Object> dashboard() {
    var u = Auth.user();
    var all = service.reservations().findAll().stream().filter(r -> r.userId == u.id()).toList();
    return Map.of(
        "reservations",
        all.size(),
        "active",
        all.stream().filter(r -> ReservationService.LIVE.contains(r.status)).count(),
        "violations",
        all.stream().filter(r -> "NO_SHOW".equals(r.status)).count());
  }

  public record Block(
      @Positive long roomId,
      @NotNull Instant startsAt,
      Instant endsAt,
      @Positive long version,
      boolean active) {}

  @PutMapping("/internal/room-blocks/{type}/{id}")
  public RoomBlock block(
      @PathVariable String type, @PathVariable String id, @Valid @RequestBody Block req) {
    return service.block(
        type, id, req.roomId(), req.startsAt(), req.endsAt(), req.version(), req.active());
  }

  @DeleteMapping("/internal/room-blocks/{type}/{id}")
  public RoomBlock release(
      @PathVariable String type, @PathVariable String id, @Valid @RequestBody Block req) {
    return service.block(
        type, id, req.roomId(), req.startsAt(), req.endsAt(), req.version(), false);
  }

  @GetMapping("/internal/rooms/{id}/usage")
  public Map<String, Boolean> usage(@PathVariable long id) {
    DomainException.check("d".equals(Auth.service()), 403, "仅公共层可查询资源管理状态");
    return Map.of(
        "inUse",
        service.reservations().findAll().stream()
                .anyMatch(
                    r ->
                        r.roomId == id
                            && ReservationService.LIVE.contains(r.status)
                            && r.endsAt.isAfter(service.clock().instant()))
            || service.blocks().findAll().stream()
                .anyMatch(
                    b ->
                        b.roomId == id
                            && b.active
                            && (b.endsAt == null || b.endsAt.isAfter(service.clock().instant()))));
  }
}
