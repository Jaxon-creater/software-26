package com.campus.m3;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import com.campus.shared.*;
import java.time.*;
import java.util.*;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

@SpringBootTest(
    properties = {
      "spring.datasource.url=jdbc:h2:mem:m3test;MODE=PostgreSQL;DATABASE_TO_LOWER=TRUE;DB_CLOSE_DELAY=-1",
      "campus.initial-delay=36000000"
    })
class RepairIntegrationTest {
  @Autowired RepairService service;
  @Autowired RepairTicketRepository tickets;
  @Autowired TicketEventRepository events;
  @Autowired JdbcTemplate jdbc;
  @MockitoBean DirectoryClient directory;
  @MockitoBean ServiceHttp http;
  @MockitoBean Clock clock;
  Instant now = Instant.parse("2030-05-01T00:00:00Z");

  @BeforeEach
  void setup() {
    events.deleteAll();
    tickets.deleteAll();
    jdbc.update("delete from outbox_events");
    when(clock.instant()).thenReturn(now);
    when(directory.room(1))
        .thenReturn(new DirectoryClient.Room(1, "R101", "楼", "", "08:00", "22:00", true));
    when(directory.policy()).thenReturn(new DirectoryClient.Policy(4, 24, 24));
    when(directory.users())
        .thenReturn(
            List.of(
                new DirectoryClient.User(
                    2, "worker", "维修员", "计算机学院", Set.of("CUSTOM_WORKER"), true, true),
                new DirectoryClient.User(
                    3, "dispatch", "调度", "计算机学院", Set.of("DISPATCHER"), true, false)));
    login(1, Set.of("repair:create"));
  }

  @AfterEach
  void clear() {
    SecurityContextHolder.clearContext();
  }

  void login(long id, Set<String> p) {
    SecurityContextHolder.getContext()
        .setAuthentication(
            new UsernamePasswordAuthenticationToken(
                new Identity(id, "u" + id, "用户", "计算机学院", Set.of(), p, 1), null, List.of()));
  }

  RepairTicket assigned() {
    var t = service.report(1, "电力", "插座损坏");
    login(3, Set.of("repair:assign"));
    service.assign(t.id, 2);
    return t;
  }

  @Test
  void fullRepairLifecycleKeepsBlockUntilAcceptance() {
    var t = assigned();
    login(2, Set.of("repair:work"));
    assertEquals("START_PENDING", service.start(t.id).status);
    service.advance(t.id);
    assertEquals("IN_PROGRESS", service.find(t.id).status);
    service.complete(t.id, "已更换插座");
    assertTrue(service.find(t.id).desiredActive);
    login(1, Set.of("repair:accept"));
    service.acceptance(t.id, true, 5, "验收通过");
    assertEquals("FINISH_PENDING", service.find(t.id).status);
    service.advance(t.id);
    assertEquals("COMPLETED", service.find(t.id).status);
    assertEquals(5, service.find(t.id).rating);
    assertFalse(service.find(t.id).desiredActive);
  }

  @Test
  void wrongWorkerCannotStart() {
    var t = assigned();
    login(9, Set.of("repair:work"));
    assertEquals(403, assertThrows(DomainException.class, () -> service.start(t.id)).status);
  }

  @Test
  void failedAcceptanceDoesNotRelease() {
    var t = assigned();
    login(2, Set.of("repair:work"));
    service.start(t.id);
    service.advance(t.id);
    service.complete(t.id, "修好了");
    login(1, Set.of("repair:accept"));
    service.acceptance(t.id, false, 0, "仍不可用");
    assertEquals("IN_PROGRESS", service.find(t.id).status);
    assertTrue(service.find(t.id).desiredActive);
  }

  @Test
  void acceptanceRequiresPermissionAndOwnershipOrDispatchAuthority() {
    var t = assigned();
    login(2, Set.of("repair:work"));
    service.start(t.id);
    service.advance(t.id);
    service.complete(t.id, "已修复");

    login(1, Set.of("repair:create"));
    assertEquals(
        403,
        assertThrows(DomainException.class, () -> service.acceptance(t.id, true, 5, "通过")).status);
    login(3, Set.of("repair:assign"));
    assertEquals(
        403,
        assertThrows(DomainException.class, () -> service.acceptance(t.id, false, 0, "返工")).status);
    login(9, Set.of("repair:accept"));
    assertEquals(
        403,
        assertThrows(DomainException.class, () -> service.acceptance(t.id, true, 5, "通过")).status);
    assertEquals("AWAITING_ACCEPTANCE", service.find(t.id).status);
    assertTrue(service.find(t.id).desiredActive);

    login(3, Set.of("repair:assign", "repair:accept"));
    assertEquals("FINISH_PENDING", service.acceptance(t.id, true, 5, "代验收通过").status);
  }

  @Test
  void downtimeNeverPretendsRepairStarted() {
    var t = assigned();
    login(2, Set.of("repair:work"));
    service.start(t.id);
    when(http.exchange(anyString(), anyString(), anyString(), any(), eq(Map.class)))
        .thenThrow(new DomainException(503, "离线"));
    service.advance(t.id);
    assertEquals("START_PENDING", service.find(t.id).status);
    assertTrue(service.find(t.id).syncPending);
  }

  @Test
  void overdueEscalatesOnlyOnce() {
    var t = assigned();
    when(clock.instant()).thenReturn(now.plusSeconds(86401));
    service.advance(t.id);
    service.advance(t.id);
    assertTrue(service.find(t.id).escalated);
    assertEquals(1, events.findAll().stream().filter(e -> e.action.equals("ESCALATE")).count());
  }

  @Test
  void inactiveTechnicianCannotReceiveAssignment() {
    when(directory.users())
        .thenReturn(
            List.of(
                new DirectoryClient.User(
                    2, "worker", "维修员", "计算机学院", Set.of("TECHNICIAN"), false, true)));
    assertEquals(400, assertThrows(DomainException.class, () -> assigned()).status);
  }

  @Test
  void technicianRoleWithoutWorkPermissionCannotReceiveAssignment() {
    when(directory.users())
        .thenReturn(
            List.of(
                new DirectoryClient.User(
                    2, "worker", "维修员", "计算机学院", Set.of("TECHNICIAN"), true, false)));
    assertEquals(400, assertThrows(DomainException.class, () -> assigned()).status);
  }
}
