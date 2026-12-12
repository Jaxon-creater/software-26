package com.campus.m1;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import com.campus.shared.*;
import java.time.*;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.*;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

@SpringBootTest(
    properties = {
      "spring.datasource.url=jdbc:h2:mem:m1test;MODE=PostgreSQL;DATABASE_TO_LOWER=TRUE;DB_CLOSE_DELAY=-1",
      "campus.initial-delay=36000000"
    })
class ReservationIntegrationTest {
  @Autowired ReservationService service;
  @Autowired ReservationRepository reservations;
  @Autowired RoomBlockRepository blocks;
  @Autowired AvailabilityEventRepository events;
  @Autowired JdbcTemplate jdbc;
  @MockitoBean DirectoryClient directory;
  @MockitoBean Clock clock;
  AtomicReference<Instant> now = new AtomicReference<>();
  Instant start = Instant.parse("2030-05-01T02:00:00Z"), end = start.plusSeconds(7200);

  @BeforeEach
  void setup() {
    events.deleteAll();
    blocks.deleteAll();
    reservations.deleteAll();
    jdbc.update("delete from outbox_events");
    now.set(start.minusSeconds(7200));
    when(clock.instant()).thenAnswer(a -> now.get());
    when(clock.withZone(any())).thenAnswer(a -> Clock.fixed(now.get(), a.getArgument(0)));
    when(clock.getZone()).thenReturn(ZoneOffset.UTC);
    var room = new DirectoryClient.Room(1, "R101", "测试楼", "计算机学院", "08:00", "22:00", true);
    var seat = new DirectoryClient.Seat(1, 1, "S01", "FIXED", true);
    when(directory.policy()).thenReturn(new DirectoryClient.Policy(4, 24, 24));
    when(directory.room(1)).thenReturn(room);
    when(directory.seat(1)).thenReturn(seat);
    login(1, "计算机学院");
  }

  @AfterEach
  void clear() {
    SecurityContextHolder.clearContext();
  }

  static void login(long id, String department) {
    SecurityContextHolder.getContext()
        .setAuthentication(
            new UsernamePasswordAuthenticationToken(
                new Identity(
                    id,
                    "student" + id,
                    "同学",
                    department,
                    Set.of("STUDENT"),
                    Set.of("reservation:create"),
                    1),
                null,
                List.of()));
  }

  static void source(String name) {
    SecurityContextHolder.getContext()
        .setAuthentication(
            new UsernamePasswordAuthenticationToken("service:" + name, null, List.of()));
  }

  @Test
  void validatesHourLimitAndAlignment() {
    assertThrows(DomainException.class, () -> service.create(1, start, start.plusSeconds(18000)));
    assertThrows(DomainException.class, () -> service.create(1, start.plusSeconds(1800), end));
    assertEquals(0, reservations.count());
  }

  @Test
  void rejectsOtherDepartment() {
    login(2, "管理学院");
    var e = assertThrows(DomainException.class, () -> service.create(1, start, end));
    assertEquals(403, e.status);
  }

  @Test
  void onlyOneConcurrentReservationWins() throws Exception {
    var pool = Executors.newFixedThreadPool(2);
    var latch = new CountDownLatch(1);
    var wins = new AtomicInteger();
    List<Future<?>> futures = new ArrayList<>();
    for (int i = 1; i <= 2; i++) {
      long id = i;
      futures.add(
          pool.submit(
              () -> {
                login(id, "计算机学院");
                try {
                  latch.await();
                  service.create(1, start, end);
                  wins.incrementAndGet();
                } catch (DomainException e) {
                  assertEquals(409, e.status);
                } catch (InterruptedException e) {
                  Thread.currentThread().interrupt();
                } finally {
                  SecurityContextHolder.clearContext();
                }
              }));
    }
    latch.countDown();
    for (var f : futures) f.get(15, TimeUnit.SECONDS);
    pool.shutdownNow();
    assertEquals(1, wins.get());
    assertEquals(1, reservations.count());
  }

  @Test
  void checkinAndNoShowAreMutuallyExclusive() {
    var r = service.create(1, start, end);
    now.set(start);
    service.checkin(r.id, service.code(1));
    now.set(start.plusSeconds(901));
    service.tick();
    assertEquals("CHECKED_IN", service.find(r.id).status);
    assertEquals(
        0, reservations.findAll().stream().filter(x -> "NO_SHOW".equals(x.status)).count());
  }

  @Test
  void noShowReleasesSeatExactlyOnce() {
    var r = service.create(1, start, end);
    now.set(start.plusSeconds(900));
    service.tick();
    service.tick();
    assertEquals("NO_SHOW", service.find(r.id).status);
    assertTrue(service.free(1, 1, start, end));
    assertEquals(1, events.findAll().stream().filter(e -> "NO_SHOW".equals(e.action)).count());
    var notice =
        jdbc.queryForObject(
            "select body from outbox_events where event_key=?", String.class, "NO_SHOW-" + r.id);
    assertTrue(notice.contains("R101 S01"));
    assertTrue(notice.contains("已取消预约"));
    assertTrue(notice.contains("释放座位"));
    assertTrue(notice.contains("记录一次违约"));
    assertFalse(notice.contains("NO_CHECK_IN"));
  }

  @Test
  void repairCancellationDoesNotBecomeViolation() {
    var r = service.create(1, start, end);
    source("m3");
    service.block("M3", "T1", 1, start.minusSeconds(1000), null, 1, true);
    now.set(start.plusSeconds(1000));
    service.tick();
    assertEquals("CANCELLED", service.find(r.id).status);
    assertEquals("MAINTENANCE", service.find(r.id).cancelReason);
    var notice =
        jdbc.queryForObject(
            "select body from outbox_events where event_key=?", String.class, "CANCELLED-" + r.id);
    assertFalse(notice.contains("违约"));
  }

  @Test
  void releasingOneRepairPreservesOtherSources() {
    source("m3");
    service.block("M3", "T1", 1, start, null, 1, true);
    service.block("M3", "T2", 1, start, null, 1, true);
    service.block("M3", "T1", 1, start, null, 2, false);
    assertFalse(service.free(1, 1, start, end));
    service.block("M3", "T2", 1, start, null, 2, false);
    assertTrue(service.free(1, 1, start, end));
  }

  @Test
  void oldRetriesCannotRecreateCancelledBlock() {
    source("m2");
    service.block("M2", "A1", 1, start, end, 2, false);
    service.block("M2", "A1", 1, start, end, 1, true);
    assertTrue(service.free(1, 1, start, end));
    assertEquals(2, blocks.findById("M2:A1").orElseThrow().sourceVersion);
  }

  @Test
  void repairReleasePreservesWholeRoomReservation() {
    source("m2");
    service.block("M2", "A1", 1, start, end, 1, true);
    source("m3");
    service.block("M3", "T1", 1, start, null, 1, true);
    service.block("M3", "T1", 1, start, null, 2, false);
    assertFalse(service.free(1, 1, start, end));
  }

  @Test
  void repeatedBlockRequestIsIdempotent() {
    source("m3");
    service.block("M3", "T1", 1, start, null, 1, true);
    service.block("M3", "T1", 1, start, null, 1, true);
    assertEquals(1, blocks.count());
    assertEquals(1, events.count());
  }

  @Test
  void serviceCannotForgeOtherSource() {
    source("m3");
    assertEquals(
        403,
        assertThrows(DomainException.class, () -> service.block("M2", "A1", 1, start, end, 1, true))
            .status);
  }

  @Test
  void pushEventsArePersistedAndDeduplicated() {
    var r = service.create(1, start, end);
    now.set(start.minusSeconds(899));
    service.tick();
    service.tick();
    assertEquals(
        1,
        jdbc.queryForObject(
            "select count(*) from outbox_events where event_key=?",
            Integer.class,
            "before-" + r.id));
    now.set(start.plusSeconds(600));
    service.tick();
    service.tick();
    assertEquals(
        1,
        jdbc.queryForObject(
            "select count(*) from outbox_events where event_key=?", Integer.class, "late-" + r.id));
  }
}
