package com.campus.m2;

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
      "spring.datasource.url=jdbc:h2:mem:m2test;MODE=PostgreSQL;DATABASE_TO_LOWER=TRUE;DB_CLOSE_DELAY=-1",
      "campus.initial-delay=36000000"
    })
class ApprovalIntegrationTest {
  @Autowired ApprovalService service;
  @Autowired RoomApplicationRepository applications;
  @Autowired ApprovalActionRepository actions;
  @Autowired JdbcTemplate jdbc;
  @MockitoBean DirectoryClient directory;
  @MockitoBean ServiceHttp http;
  @MockitoBean Clock clock;
  Instant now = Instant.parse("2030-05-01T00:00:00Z"), start = now.plusSeconds(86400 + 3600);

  @BeforeEach
  void setup() {
    actions.deleteAll();
    applications.deleteAll();
    jdbc.update("delete from outbox_events");
    when(clock.instant()).thenReturn(now);
    when(directory.room(1))
        .thenReturn(new DirectoryClient.Room(1, "R101", "楼", "计算机学院", "08:00", "22:00", true));
    when(directory.policy()).thenReturn(new DirectoryClient.Policy(4, 24, 24));
    login(1, "计算机学院", Set.of("room:apply"));
  }

  @AfterEach
  void clear() {
    SecurityContextHolder.clearContext();
  }

  void login(long id, String dept, Set<String> p) {
    SecurityContextHolder.getContext()
        .setAuthentication(
            new UsernamePasswordAuthenticationToken(
                new Identity(id, "u" + id, "用户", dept, Set.of(), p, 1), null, List.of()));
  }

  RoomApplication create() {
    return service.create(1, start, start.plusSeconds(3600), "学习交流", 10);
  }

  @Test
  void twoLevelsAndRealSyncRequired() {
    var a = create();
    login(2, "计算机学院", Set.of("approval:level1"));
    assertEquals("PENDING2", service.decision(a.id, true, "通过").status);
    login(3, "计算机学院", Set.of("approval:level2"));
    assertEquals("SYNC_PENDING", service.decision(a.id, true, "通过").status);
    service.advance(a.id);
    assertEquals("APPROVED", service.find(a.id).status);
    verify(http)
        .exchange(
            eq("m1"), eq("PUT"), eq("/internal/room-blocks/M2/" + a.id), any(), eq(Map.class));
  }

  @Test
  void ownAndWrongDepartmentApprovalsRejected() {
    var a = create();
    login(1, "计算机学院", Set.of("approval:level1"));
    assertEquals(
        403, assertThrows(DomainException.class, () -> service.decision(a.id, true, "通过")).status);
    login(2, "管理学院", Set.of("approval:level1"));
    assertThrows(DomainException.class, () -> service.decision(a.id, true, "通过"));
  }

  @Test
  void failureStaysPendingThenRecovers() {
    var a = create();
    login(2, "计算机学院", Set.of("approval:level1"));
    service.decision(a.id, true, "通过");
    login(3, "计算机学院", Set.of("approval:level2"));
    service.decision(a.id, true, "通过");
    when(http.exchange(anyString(), anyString(), anyString(), any(), eq(Map.class)))
        .thenThrow(new DomainException(503, "网络失败"));
    service.advance(a.id);
    assertTrue(service.find(a.id).syncPending);
    assertEquals("SYNC_PENDING", service.find(a.id).status);
    when(http.exchange(anyString(), anyString(), anyString(), any(), eq(Map.class)))
        .thenReturn(Map.of("ok", true));
    service.advance(a.id);
    assertEquals("APPROVED", service.find(a.id).status);
  }

  @Test
  void timeoutCancelsAndWritesTombstone() {
    var a = create();
    when(clock.instant()).thenReturn(a.expiresAt.plusSeconds(1));
    service.advance(a.id);
    assertEquals("EXPIRED", service.find(a.id).status);
    assertFalse(service.find(a.id).desiredActive);
  }

  @Test
  void rejectionReleasesOnlyOwnSource() {
    var a = create();
    login(2, "计算机学院", Set.of("approval:level1"));
    service.decision(a.id, false, "资料不完整");
    service.advance(a.id);
    assertEquals("REJECTED", service.find(a.id).status);
    assertFalse(service.find(a.id).desiredActive);
  }

  @Test
  void delayedSyncNeverApprovesPastStart() {
    var a = create();
    login(2, "计算机学院", Set.of("approval:level1"));
    service.decision(a.id, true, "通过");
    login(3, "计算机学院", Set.of("approval:level2"));
    service.decision(a.id, true, "通过");
    when(clock.instant()).thenReturn(a.startsAt.plusSeconds(1));
    service.advance(a.id);
    assertEquals("EXPIRED", service.find(a.id).status);
    assertFalse(service.find(a.id).desiredActive);
  }
}
