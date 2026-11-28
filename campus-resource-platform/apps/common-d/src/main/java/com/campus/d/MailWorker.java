package com.campus.d;

import org.springframework.core.env.Environment;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
public class MailWorker {
  private final NotificationRepository notices;
  private final CampusUserRepository users;
  private final JavaMailSender mail;
  private final Environment env;

  public MailWorker(
      NotificationRepository notices,
      CampusUserRepository users,
      JavaMailSender mail,
      Environment env) {
    this.notices = notices;
    this.users = users;
    this.mail = mail;
    this.env = env;
  }

  @Scheduled(
      initialDelayString = "${campus.initial-delay:5000}",
      fixedDelayString = "${campus.mail-delay:15000}")
  public void deliver() {
    if (!env.getProperty("campus.mail-enabled", Boolean.class, false)) return;
    for (var n :
        notices.findAll().stream()
            .filter(x -> !"SENT".equals(x.mailStatus) && x.attempts < 10)
            .limit(20)
            .toList()) {
      try {
        var u = users.findById(n.userId).orElseThrow();
        if (u.email == null || u.email.isBlank()) continue;
        var m = new SimpleMailMessage();
        m.setFrom(env.getRequiredProperty("campus.mail-from"));
        m.setTo(u.email);
        m.setSubject(n.title);
        m.setText(n.message);
        mail.send(m);
        n.mailStatus = "SENT";
      } catch (Exception e) {
        n.mailStatus = "FAILED";
      }
      n.attempts++;
      notices.save(n);
    }
  }
}
