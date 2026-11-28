package com.campus.d;

import jakarta.persistence.*;
import java.time.Instant;

@Entity
@Table(name = "notifications")
public class Notification {
  @Id public String id;

  @Column(name = "user_id")
  public long userId;

  @Column(name = "event_key")
  public String eventKey;

  @Column(name = "title")
  public String title;

  @Column(name = "message", length = 4000)
  public String message;

  @Column(name = "created_at")
  public Instant createdAt;

  @Column(name = "read_at")
  public Instant readAt;

  @Column(name = "mail_status")
  public String mailStatus;

  @Column(name = "attempts")
  public int attempts;
}
