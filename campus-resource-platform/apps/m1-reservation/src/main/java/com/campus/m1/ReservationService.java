package com.campus.m1;

import com.campus.shared.*;
import java.nio.charset.StandardCharsets;
import java.time.*;
import java.util.*;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ReservationService {
  static final Set<String> LIVE = Set.of("BOOKED", "CHECKED_IN");
  static final ZoneId ZONE = ZoneId.of("Asia/Shanghai");
  final ReservationRepository reservations;
  final RoomBlockRepository blocks;
  final AvailabilityEventRepository events;
  final CapacityLockRepository lock;
  final DirectoryClient directory;
  final Outbox outbox;
  final Clock clock;
  final String checkinSecret;

  public ReservationService(
      ReservationRepository reservations,
      RoomBlockRepository blocks,
      AvailabilityEventRepository events,
      CapacityLockRepository lock,
      DirectoryClient directory,
      Outbox outbox,
      Clock clock,
      @Value("${campus.checkin-secret}") String checkinSecret) {
    this.reservations = reservations;
    this.blocks = blocks;
    this.events = events;
    this.lock = lock;
    this.directory = directory;
    this.outbox = outbox;
    this.clock = clock;
    this.checkinSecret = checkinSecret;
  }

  public static boolean overlaps(Instant a, Instant b, Instant c, Instant d) {
    return (d == null || a.isBefore(d)) && (b == null || c.isBefore(b));
  }

  public static void validateHours(Instant start, Instant end, int max) {
    DomainException.check(start != null && end != null && start.isBefore(end), 400, "结束时间必须晚于开始时间");
    var a = start.atZone(ZONE);
    var b = end.atZone(ZONE);
    DomainException.check(
        a.getMinute() == 0
            && a.getSecond() == 0
            && a.getNano() == 0
            && b.getMinute() == 0
            && b.getSecond() == 0
            && b.getNano() == 0,
        400,
        "预约必须以整点小时为单位");
    DomainException.check(
        Duration.between(start, end).compareTo(Duration.ofHours(max)) <= 0,
        400,
        "单次预约不能超过 " + max + " 小时");
  }
  

  public void validateRoom(
      DirectoryClient.Room room, Instant start, Instant end, String department) {
    DomainException.check(DirectoryClient.allowed(room, department), 403, "该教室未开放或仅对所属院系开放");
    var a = start.atZone(ZONE);
    var b = end.atZone(ZONE);
    DomainException.check(
        a.toLocalDate().equals(b.toLocalDate())
            && !a.toLocalTime().isBefore(LocalTime.parse(room.opensAt()))
            && !b.toLocalTime().isAfter(LocalTime.parse(room.closesAt())),
        400,
        "预约超出教室开放时间");
  }

  public boolean free(long roomId, long seatId, Instant start, Instant end) {
    return reservations.findAll().stream()
            .noneMatch(
                r ->
                    r.seatId == seatId
                        && LIVE.contains(r.status)
                        && overlaps(start, end, r.startsAt, r.endsAt))
        && blocks.findAll().stream()
            .noneMatch(
                b -> b.active && b.roomId == roomId && overlaps(start, end, b.startsAt, b.endsAt));
  }

  @Transactional
  public Reservation create(long seatId, Instant start, Instant end) {
    var actor = Auth.require("reservation:create");
    lock.acquire();
    validateHours(start, end, directory.policy().maxHours());
    DomainException.check(start.isAfter(clock.instant()), 400, "请选择将来的预约时间");
    var seat = directory.seat(seatId);
    var room = directory.room(seat.roomId());
    validateRoom(room, start, end, actor.department());
    DomainException.check(seat.active(), 409, "座位已停用");
    DomainException.check(free(room.id(), seatId, start, end), 409, "座位已被预约、整室占用或维修下架");
    DomainException.check(
        reservations.findAll().stream()
            .noneMatch(
                r ->
                    r.userId == actor.id()
                        && LIVE.contains(r.status)
                        && overlaps(start, end, r.startsAt, r.endsAt)),
        409,
        "你已有重叠时段预约");
    var r = new Reservation();
    r.id = UUID.randomUUID().toString();
    r.userId = actor.id();
    r.userName = actor.name();
    r.roomId = room.id();
    r.roomName = room.name();
    r.seatId = seatId;
    r.seatCode = seat.code();
    r.startsAt = start;
    r.endsAt = end;
    r.status = "BOOKED";
    r.createdAt = clock.instant();
    reservations.save(r);
    event(r.roomId, r.seatId, "M1", r.id, "BOOK", "个人预约", actor.id());
    outbox.notification(
        "book-" + r.id, r.userId, "预约成功", r.roomName + " " + r.seatCode + " " + start.atZone(ZONE));
    return r;
  }

  @Transactional
  public Reservation cancel(String id) {
    lock.acquire();
    var r = find(id);
    var actor = Auth.user();
    DomainException.check(
        actor.id() == r.userId || actor.can("reservation:manage"), 403, "无权取消他人预约");
    DomainException.check(LIVE.contains(r.status), 409, "预约已结束或已取消");
    cancelRecord(r, "CANCELLED", "USER_CANCEL", actor.id());
    return r;
  }

  private void cancelRecord(Reservation r, String status, String reason, long actor) {
    r.status = status;
    r.cancelReason = reason;
    reservations.save(r);
    event(r.roomId, r.seatId, "M1", r.id, status, reason, actor);
    boolean noShow = "NO_SHOW".equals(status);
    String seat = r.roomName + " " + r.seatCode;
    outbox.notification(
        status + "-" + r.id,
        r.userId,
        noShow ? "未签到，预约已取消并记录一次违约" : "预约状态更新",
        noShow
            ? "您在 " + seat + " 的预约开始后 15 分钟内未签到，系统已取消预约、释放座位，并记录一次违约。"
            : seat + "：" + reason);
  }

  @Transactional
  public Reservation checkin(String id, String code) {
    lock.acquire();
    var r = find(id);
    DomainException.check(r.userId == Auth.user().id(), 403, "只能签到本人预约");
    DomainException.check("BOOKED".equals(r.status), 409, "预约不能重复签到或已失效");
    var now = clock.instant();
    DomainException.check(
        !now.isBefore(r.startsAt.minusSeconds(900)) && now.isBefore(r.startsAt.plusSeconds(900)),
        409,
        "签到窗口为开始前 15 分钟至开始后 15 分钟");
    DomainException.check(code != null && code.equals(code(r.roomId)), 400, "教室编码错误或已过期");
    r.status = "CHECKED_IN";
    r.checkedAt = now;
    reservations.save(r);
    event(r.roomId, r.seatId, "M1", r.id, "CHECK_IN", "编码签到", r.userId);
    return r;
  }

  public String code(long room) {
    try {
      var mac = Mac.getInstance("HmacSHA256");
      mac.init(new SecretKeySpec(checkinSecret.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
      byte[] bytes =
          mac.doFinal(
              (room + ":" + LocalDate.now(clock.withZone(ZONE))).getBytes(StandardCharsets.UTF_8));
      long value = java.nio.ByteBuffer.wrap(bytes).getLong() & Long.MAX_VALUE;
      return String.format("%06d", value % 1000000);
    } catch (Exception e) {
      throw new IllegalStateException(e);
    }
  }

  public Reservation find(String id) {
    return reservations.findById(id).orElseThrow(() -> new DomainException(404, "预约不存在"));
  }

  public void event(
      long room, Long seat, String type, String source, String action, String detail, long actor) {
    var e = new AvailabilityEvent();
    e.id = UUID.randomUUID().toString();
    e.roomId = room;
    e.seatId = seat;
    e.sourceType = type;
    e.sourceId = source;
    e.action = action;
    e.detail = detail;
    e.actorId = actor;
    e.createdAt = clock.instant();
    events.save(e);
    outbox.audit("event-" + e.id, action, source, detail, actor);
  }

  @Transactional
  public RoomBlock block(
      String type,
      String source,
      long room,
      Instant start,
      Instant end,
      long version,
      boolean active) {
    DomainException.check(
        Set.of("M2", "M3").contains(type) && Auth.service().equals(type.toLowerCase()),
        403,
        "不能伪造其他模块的来源");
    DomainException.check(
        start != null && version > 0 && (end == null || start.isBefore(end)), 400, "限制时间或版本不合法");
    lock.acquire();
    String id = type + ":" + source;
    var old = blocks.findById(id);
    if (old.isPresent()) {
      var prior = old.get();
      DomainException.check(prior.roomId == room, 409, "来源不可转移到其他教室");
      if (version < prior.sourceVersion) return prior;
      if (version == prior.sourceVersion) {
        DomainException.check(
            prior.active == active
                && prior.startsAt.equals(start)
                && Objects.equals(prior.endsAt, end),
            409,
            "同版本请求内容不一致");
        return prior;
      }
    }
    if (active && "M2".equals(type)) {
      DomainException.check(
          reservations.findAll().stream()
              .noneMatch(
                  r ->
                      r.roomId == room
                          && LIVE.contains(r.status)
                          && overlaps(start, end, r.startsAt, r.endsAt)),
          409,
          "已有个人预约");
      DomainException.check(
          blocks.findAll().stream()
              .noneMatch(
                  b ->
                      b.active
                          && !b.id.equals(id)
                          && b.roomId == room
                          && overlaps(start, end, b.startsAt, b.endsAt)),
          409,
          "已有整室占用或维修");
    }
    var b = old.orElseGet(RoomBlock::new);
    b.id = id;
    b.roomId = room;
    b.sourceType = type;
    b.sourceId = source;
    b.sourceVersion = version;
    b.startsAt = start;
    b.endsAt = end;
    b.active = active;
    blocks.save(b);
    if (active && "M3".equals(type)) {
      for (var r : reservations.findAll())
        if (r.roomId == room && LIVE.contains(r.status) && r.endsAt.isAfter(clock.instant()))
          cancelRecord(r, "CANCELLED", "MAINTENANCE", -1);
      for (var other : blocks.findAll())
        if (other.roomId == room
            && other.active
            && "M2".equals(other.sourceType)
            && (other.endsAt == null || other.endsAt.isAfter(clock.instant())))
          outbox.enqueue(
              "impacted-" + source + "-" + other.sourceId,
              "m2",
              "POST",
              "/internal/applications/" + other.sourceId + "/impacted",
              Map.of("reason", "教室维修，请联系管理员协调"));
    }
    event(
        room, null, type, source, active ? "BLOCK" : "RELEASE", active ? "创建资源限制" : "解除本来源限制", -1);
    return b;
  }

  @Transactional
  public void tick() {
    lock.acquire();
    var now = clock.instant();
    for (var r : reservations.findAll()) {
      if ("BOOKED".equals(r.status)) {
        if (!now.isBefore(r.startsAt.plusSeconds(900))) {
          cancelRecord(r, "NO_SHOW", "NO_CHECK_IN", -1);
          continue;
        }
        if (!r.beforeSent
            && !now.isBefore(r.startsAt.minusSeconds(900))
            && now.isBefore(r.startsAt)) {
          outbox.notification(
              "before-" + r.id, r.userId, "预约即将开始", r.roomName + " " + r.seatCode + "，请按时到场签到");
          r.beforeSent = true;
        }
        if (!r.lateSent && !now.isBefore(r.startsAt.plusSeconds(600))) {
          outbox.notification("late-" + r.id, r.userId, "请尽快签到", "开始后 15 分钟仍未签到将自动取消并记违约");
          r.lateSent = true;
        }
        reservations.save(r);
      } else if ("CHECKED_IN".equals(r.status) && !now.isBefore(r.endsAt)) {
        r.status = "COMPLETED";
        reservations.save(r);
        event(r.roomId, r.seatId, "M1", r.id, "COMPLETE", "正常结束", -1);
      }
    }
  }

  public ReservationRepository reservations() {
    return reservations;
  }

  public RoomBlockRepository blocks() {
    return blocks;
  }

  public AvailabilityEventRepository events() {
    return events;
  }

  public Clock clock() {
    return clock;
  }
}
