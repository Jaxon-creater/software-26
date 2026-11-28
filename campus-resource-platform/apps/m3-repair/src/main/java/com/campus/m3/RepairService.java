package com.campus.m3;

import com.campus.shared.*;
import java.time.*;
import java.util.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class RepairService {
  final RepairTicketRepository tickets;
  final TicketEventRepository events;
  final DirectoryClient directory;
  final ServiceHttp http;
  final Outbox outbox;
  final Clock clock;

  public RepairService(
      RepairTicketRepository tickets,
      TicketEventRepository events,
      DirectoryClient directory,
      ServiceHttp http,
      Outbox outbox,
      Clock clock) {
    this.tickets = tickets;
    this.events = events;
    this.directory = directory;
    this.http = http;
    this.outbox = outbox;
    this.clock = clock;
  }

  public RepairTicket find(String id) {
    return tickets.findById(id).orElseThrow(() -> new DomainException(404, "工单不存在"));
  }

  private RepairTicket locked(String id) {
    return tickets.locked(id).orElseThrow(() -> new DomainException(404, "工单不存在"));
  }

  @Transactional
  public RepairTicket report(long roomId, String category, String description) {
    var u = Auth.require("repair:create");
    var room = directory.room(roomId);
    var t = new RepairTicket();
    t.id = UUID.randomUUID().toString();
    t.roomId = roomId;
    t.roomName = room.name();
    t.reporterId = u.id();
    t.reporterName = u.name();
    t.category = category;
    t.description = description;
    t.status = "REPORTED";
    t.createdAt = clock.instant();
    tickets.save(t);
    event(t, "REPORT", description, u.id());
    return t;
  }

  @Transactional
  public RepairTicket assign(String id, long worker) {
    var u = Auth.require("repair:assign");
    var t = locked(id);
    DomainException.check(Set.of("REPORTED", "ASSIGNED").contains(t.status), 409, "该工单不能重新派单");
    var technician =
        directory.users().stream()
            .filter(
                x ->
                    x.id() == worker
                        && x.active()
                        && (x.roles().contains("TECHNICIAN") || x.roles().contains("ADMIN")))
            .findFirst()
            .orElseThrow(() -> new DomainException(400, "请选择维修人员"));
    t.assignedTo = worker;
    t.assignedName = technician.name();
    t.status = "ASSIGNED";
    t.dueAt = clock.instant().plus(Duration.ofHours(directory.policy().repairHours()));
    t.escalated = false;
    tickets.save(t);
    event(t, "ASSIGN", "派给 " + technician.name(), u.id());
    outbox.notification(
        "assigned-" + t.id + "-" + UUID.randomUUID(),
        worker,
        "新的维修任务",
        t.roomName + "：" + t.description);
    return t;
  }

  @Transactional
  public RepairTicket start(String id) {
    var t = locked(id);
    var u = worker(t);
    DomainException.check("ASSIGNED".equals(t.status), 409, "请先派单且不要重复开始维修");
    t.maintenanceAt = clock.instant();
    sync(t, true, "IN_PROGRESS");
    t.status = "START_PENDING";
    tickets.save(t);
    event(t, "START", "等待资源下架确认", u.id());
    return t;
  }

  @Transactional
  public RepairTicket complete(String id, String note) {
    var t = locked(id);
    var u = worker(t);
    DomainException.check("IN_PROGRESS".equals(t.status), 409, "工单不在维修中");
    t.status = "AWAITING_ACCEPTANCE";
    t.workNote = note;
    tickets.save(t);
    event(t, "COMPLETE", note, u.id());
    outbox.notification(
        "await-" + t.id + "-" + UUID.randomUUID(), t.reporterId, "维修已提交完工，请验收", note);
    return t;
  }

  @Transactional
  public RepairTicket acceptance(String id, boolean pass, int rating, String note) {
    var u = Auth.user();
    var t = locked(id);
    DomainException.check(u.id() == t.reporterId || u.can("repair:assign"), 403, "仅报修人或指定调度角色可验收");
    DomainException.check("AWAITING_ACCEPTANCE".equals(t.status), 409, "当前不能验收");
    t.acceptanceNote = note;
    if (pass) {
      DomainException.check(rating >= 1 && rating <= 5, 400, "请给出 1–5 分评价");
      t.rating = rating;
      sync(t, false, "COMPLETED");
      t.status = "FINISH_PENDING";
    } else {
      t.status = "IN_PROGRESS";
      t.rating = null;
    }
    tickets.save(t);
    event(t, pass ? "ACCEPT" : "REJECT_ACCEPTANCE", note, u.id());
    return t;
  }

  @Transactional
  public RepairTicket cancel(String id) {
    var u = Auth.user();
    var t = locked(id);
    DomainException.check(u.id() == t.reporterId || u.can("repair:assign"), 403, "只能取消本人报修");
    DomainException.check(
        Set.of("REPORTED", "ASSIGNED", "START_PENDING").contains(t.status), 409, "已开始维修的工单不能直接取消");
    if (t.maintenanceAt == null) t.maintenanceAt = t.createdAt;
    sync(t, false, "CANCELLED");
    t.status = "CANCEL_PENDING";
    tickets.save(t);
    event(t, "CANCEL", "申请取消", u.id());
    return t;
  }

  private Identity worker(RepairTicket t) {
    var u = Auth.require("repair:work");
    DomainException.check(
        Objects.equals(t.assignedTo, u.id()) || u.can("repair:assign"), 403, "只能处理分配给自己的工单");
    return u;
  }

  private void sync(RepairTicket t, boolean active, String target) {
    t.syncVersion++;
    t.syncPending = true;
    t.desiredActive = active;
    t.targetStatus = target;
    t.lastError = null;
  }

  public boolean visible(RepairTicket t, Identity u) {
    return t.reporterId == u.id() || Objects.equals(t.assignedTo, u.id()) || u.can("repair:assign");
  }

  public void event(RepairTicket t, String action, String detail, long actor) {
    var e = new TicketEvent();
    e.id = UUID.randomUUID().toString();
    e.ticketId = t.id;
    e.action = action;
    e.detail = detail;
    e.actorId = actor;
    e.createdAt = clock.instant();
    events.save(e);
    outbox.audit(e.id, action, t.id, detail, actor);
  }

  @Transactional
  public void advance(String id) {
    var t = locked(id);
    if (t.syncPending) {
      try {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("roomId", t.roomId);
        body.put("startsAt", t.maintenanceAt.toString());
        body.put("endsAt", null);
        body.put("version", t.syncVersion);
        body.put("active", t.desiredActive);
        http.exchange("m1", "PUT", "/internal/room-blocks/M3/" + t.id, body, Map.class);
        t.status = t.targetStatus;
        t.syncPending = false;
        t.lastError = null;
        if ("COMPLETED".equals(t.status)) t.completedAt = clock.instant();
        outbox.notification(
            t.id + "-sync-" + t.syncVersion, t.reporterId, "报修工单状态更新", t.roomName + "：" + t.status);
      } catch (DomainException e) {
        t.lastError = e.getMessage();
      }
    }
    if (!t.escalated
        && t.dueAt != null
        && !clock.instant().isBefore(t.dueAt)
        && Set.of("ASSIGNED", "START_PENDING", "IN_PROGRESS").contains(t.status)) {
      for (var user : directory.users())
        if (user.roles().contains("DISPATCHER") || user.roles().contains("ADMIN"))
          outbox.notification(
              "escalate-" + t.id + "-" + user.id(),
              user.id(),
              "维修超时升级",
              t.roomName + " 工单 " + t.id + " 已超过处理时限");
      t.escalated = true;
      event(t, "ESCALATE", "处理超时，已通知调度和管理员", -1);
    }
    tickets.save(t);
  }

  public RepairTicketRepository tickets() {
    return tickets;
  }

  public TicketEventRepository events() {
    return events;
  }
}
