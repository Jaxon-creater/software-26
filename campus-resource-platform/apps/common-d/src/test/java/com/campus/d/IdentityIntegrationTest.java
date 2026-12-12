package com.campus.d;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import com.campus.shared.*;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.transaction.annotation.Transactional;

@SpringBootTest(
    properties = {
      "spring.datasource.url=jdbc:h2:mem:dtest;MODE=PostgreSQL;DATABASE_TO_LOWER=TRUE;DB_CLOSE_DELAY=-1",
      "campus.initial-delay=36000000",
      "campus.mail-enabled=true",
      "management.health.mail.enabled=false"
    })
class IdentityIntegrationTest {
  @Autowired DirectoryService service;
  @Autowired CampusUserRepository users;
  @Autowired RoomRepository rooms;
  @Autowired SeedData seed;
  @Autowired MailWorker worker;
  @Autowired NotificationRepository notices;
  @MockitoBean JavaMailSender sender;

  @Test
  void passwordIsHashedAndWrongPasswordFails() {
    var u =
        users.findAll().stream()
            .filter(x -> x.username.equals("student"))
            .findFirst()
            .orElseThrow();
    assertNotEquals("Campus2026!", u.passwordHash);
    assertThrows(DomainException.class, () -> service.login("student", "wrong"));
  }

  @Test
  void loginAndVersionInvalidation() {
    String token = service.login("student", "Campus2026!");
    var identity = service.verify(token);
    assertTrue(identity.can("reservation:create"));
    var u = users.findById(identity.id()).orElseThrow();
    u.tokenVersion++;
    users.save(u);
    assertThrows(DomainException.class, () -> service.verify(token));
  }

  @Test
  @Transactional
  void repairEligibilityFollowsEffectivePermissionsInBothDirectories() {
    var role = new Role();
    role.id = "CUSTOM_REPAIR";
    role.label = "自定义维修员";
    role.permissions = "repair:work";
    var saved = service.roles().save(role);
    var user =
        users.findAll().stream()
            .filter(u -> u.username.equals("student"))
            .findFirst()
            .orElseThrow();
    user.roles = "STUDENT,CUSTOM_REPAIR";
    assertTrue(service.directoryUser(user).canRepair());
    assertEquals(true, service.userView(user).get("canRepair"));

    saved.permissions = "seat:read";
    assertFalse(service.directoryUser(user).canRepair());
    assertEquals(false, service.userView(user).get("canRepair"));
  }

  @Test
  void seedIsIdempotent() {
    long count = users.count(), spaces = rooms.count();
    seed.run();
    assertEquals(count, users.count());
    assertEquals(spaces, rooms.count());
  }

  private Notification notice() {
    var n = new Notification();
    n.id = java.util.UUID.randomUUID().toString();
    n.eventKey = n.id;
    n.userId = users.findAll().getFirst().id;
    n.title = "提醒";
    n.message = "请按时签到";
    n.createdAt = java.time.Instant.now();
    n.mailStatus = "PENDING";
    return notices.save(n);
  }

  @Test
  void mailSuccessUsesPersistedNotification() {
    var n = notice();
    worker.deliver();
    assertEquals("SENT", notices.findById(n.id).orElseThrow().mailStatus);
    verify(sender, atLeastOnce()).send(any(SimpleMailMessage.class));
  }

  @Test
  void failedMailStaysRetryable() {
    var n = notice();
    doThrow(new org.springframework.mail.MailSendException("offline"))
        .when(sender)
        .send(any(SimpleMailMessage.class));
    worker.deliver();
    assertEquals("FAILED", notices.findById(n.id).orElseThrow().mailStatus);
    reset(sender);
    worker.deliver();
    assertEquals("SENT", notices.findById(n.id).orElseThrow().mailStatus);
  }
}
