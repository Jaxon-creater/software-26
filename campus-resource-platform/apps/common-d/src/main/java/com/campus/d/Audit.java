package com.campus.d;

import jakarta.persistence.*;
import java.time.Instant;

@Entity
@Table(name = "audit_logs")
public class Audit {
  @Id public String id;

  @Column(name = "actor_id")
  public long actorId;

  @Column(name = "source")
  public String source;

  @Column(name = "action")
  public String action;

  @Column(name = "object_id")
  public String objectId;

  @Column(name = "detail", length = 4000)
  public String detail;

  @Column(name = "created_at")
  public Instant createdAt;
}
