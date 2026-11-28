package com.campus.m2;

import com.campus.shared.*;
import java.time.*;
import java.util.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ApprovalService {
  final RoomApplicationRepository applications;
  final ApprovalActionRepository actions;
  final DirectoryClient directory;
  final ServiceHttp http;
  final Outbox outbox;
  final Clock clock;

  public ApprovalService(
      RoomApplicationRepository applications,
      ApprovalActionRepository actions,
      DirectoryClient directory,
      ServiceHttp http,
      Outbox outbox,
      Clock clock) {
    this.applications = applications;
    this.actions = actions;
    this.directory = directory;
    this.http = http;
    this.outbox = outbox;
    this.clock = clock;
  }

  public RoomApplication find(String id) {
    return applications.findById(id).orElseThrow(() -> new DomainException(404, "申请不存在"));
  }

  private RoomApplication locked(String id) {
    return applications.locked(id).orElseThrow(() -> new DomainException(404, "申请不存在"));
  }

  @Transactional
  public RoomApplication create(
      long roomId, Instant start, Instant end, String reason, int participants) {
    var u = Auth.require("room:apply");
    var room = directory.room(roomId);
    var zone = ZoneId.of("Asia/Shanghai");
    DomainException.check(start.isAfter(clock.instant()) && end.isAfter(start), 400, "请选择将来的有效时间段");
    var a = start.atZone(zone);
    var b = end.atZone(zone);
    DomainException.check(
        a.getMinute() == 0
            && a.getSecond() == 0
            && a.getNano() == 0
            && b.getMinute() == 0
            && b.getSecond() == 0
            && b.getNano() == 0,
        400,
        "请选择整点小时");
    DomainException.check(DirectoryClient.allowed(room, u.department()), 403, "教室未开放或院系不匹配");
    DomainException.check(
        a.toLocalDate().equals(b.toLocalDate())
            && !a.toLocalTime().isBefore(LocalTime.parse(room.opensAt()))
            && !b.toLocalTime().isAfter(LocalTime.parse(room.closesAt())),
        400,
        "申请超出开放时间");
    var r = new RoomApplication();
    r.id = UUID.randomUUID().toString();
    r.applicantId = u.id();
    r.applicantName = u.name();
    r.department = u.department();
    r.roomId = roomId;
    r.roomName = room.name();
    r.startsAt = start;
    r.endsAt = end;
    r.reason = reason;
    r.participants = participants;
    r.status = "PENDING1";
    r.createdAt = clock.instant();
    r.expiresAt = deadline(start);
    applications.save(r);
    action(r, u, "SUBMIT", "提交申请");
    return r;
  }

  private Instant deadline(Instant start) {
    var deadline = clock.instant().plus(Duration.ofHours(directory.policy().approvalHours()));
    return deadline.isBefore(start) ? deadline : start;
  }

  @Transactional
  public RoomApplication decision(String id, boolean approve, String comment) {
    var u = Auth.user();
    var a = locked(id);
    DomainException.check(Set.of("PENDING1", "PENDING2").contains(a.status), 409, "申请不在待审批状态");
    DomainException.check(clock.instant().isBefore(a.expiresAt), 409, "审批已超时，等待自动撤销");
    DomainException.check(a.applicantId != u.id(), 403, "不能审批自己的申请");
    if ("PENDING1".equals(a.status)) {
      Auth.require("approval:level1");
      DomainException.check(
          u.can("user:manage") || Objects.equals(u.department(), a.department), 403, "只能审批负责院系的申请");
    } else Auth.require("approval:level2");
    action(a, u, approve ? "APPROVE" : "REJECT", comment);
    if (!approve) {
      sync(a, false, "REJECTED");
      a.status = "CANCEL_PENDING";
    } else if ("PENDING1".equals(a.status)) {
      a.status = "PENDING2";
      a.expiresAt = deadline(a.startsAt);
    } else {
      a.status = "SYNC_PENDING";
      sync(a, true, "APPROVED");
    }
    return applications.save(a);
  }

  @Transactional
  public RoomApplication cancel(String id) {
    var u = Auth.user();
    var a = locked(id);
    DomainException.check(a.applicantId == u.id() || u.can("room:manage"), 403, "只能撤销本人申请");
    DomainException.check(
        !Set.of("CANCELLED", "REJECTED", "EXPIRED", "CONFLICT", "CANCEL_PENDING").contains(a.status)
            && clock.instant().isBefore(a.startsAt),
        409,
        "当前状态不可撤销");
    sync(a, false, "CANCELLED");
    a.status = "CANCEL_PENDING";
    action(a, u, "CANCEL", "申请撤销，等待解除占用确认");
    return applications.save(a);
  }

  private void sync(RoomApplication a, boolean active, String target) {
    a.syncVersion++;
    a.syncPending = true;
    a.desiredActive = active;
    a.targetStatus = target;
    a.lastError = null;
  }

  public void action(RoomApplication a, Identity u, String action, String comment) {
    var e = new ApprovalAction();
    e.id = UUID.randomUUID().toString();
    e.applicationId = a.id;
    e.actorId = u.id();
    e.actorName = u.name();
    e.action = action;
    e.comment = comment == null ? "" : comment;
    e.createdAt = clock.instant();
    actions.save(e);
    outbox.audit(e.id, action, a.id, e.comment.isBlank() ? action : e.comment, u.id());
  }

  @Transactional
  public void advance(String id) {
    var a = locked(id);
    var now = clock.instant();
    if (Set.of("PENDING1", "PENDING2").contains(a.status) && !now.isBefore(a.expiresAt)) {
      sync(a, false, "EXPIRED");
      a.status = "CANCEL_PENDING";
    }
    if (a.syncPending && a.desiredActive && !now.isBefore(a.startsAt)) {
      sync(a, false, "EXPIRED");
      a.status = "CANCEL_PENDING";
    }
    if (a.syncPending) {
      try {
        http.exchange(
            "m1",
            "PUT",
            "/internal/room-blocks/M2/" + a.id,
            Map.of(
                "roomId",
                a.roomId,
                "startsAt",
                a.startsAt.toString(),
                "endsAt",
                a.endsAt.toString(),
                "version",
                a.syncVersion,
                "active",
                a.desiredActive),
            Map.class);
        a.syncPending = false;
        a.status = a.targetStatus;
        a.lastError = null;
        outbox.notification(
            a.id + "-sync-" + a.syncVersion,
            a.applicantId,
            "教室申请状态更新",
            a.roomName + "：" + a.status);
      } catch (DomainException e) {
        a.lastError = e.getMessage();
        if (e.status == 409 && a.desiredActive) {
          sync(a, false, "CONFLICT");
          a.status = "CANCEL_PENDING";
          a.lastError = "最终占用冲突，正在确认解除本来源限制";
        }
      }
    }
    applications.save(a);
  }

  @Transactional
  public void impacted(String id, String reason) {
    DomainException.check("m1".equals(Auth.service()), 403, "仅 M1 可报告资源影响");
    var a = locked(id);
    if (Set.of("APPROVED", "IMPACTED").contains(a.status)) {
      a.status = "IMPACTED";
      a.lastError = reason;
      applications.save(a);
      outbox.notification("impacted-" + a.id, a.applicantId, "已批准教室受维修影响", reason);
    }
  }

  public boolean visible(RoomApplication a, Identity u) {
    return a.applicantId == u.id()
        || u.can("room:manage")
        || u.can("approval:level2")
        || (u.can("approval:level1") && Objects.equals(u.department(), a.department));
  }

  public RoomApplicationRepository applications() {
    return applications;
  }

  public ApprovalActionRepository actions() {
    return actions;
  }
}
