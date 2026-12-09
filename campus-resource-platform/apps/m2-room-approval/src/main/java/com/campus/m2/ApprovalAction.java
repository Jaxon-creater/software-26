package com.campus.m2;

import jakarta.persistence.*;
import java.time.Instant;

@Entity
@Table(name = "approval_actions")
public class ApprovalAction {
  @Id public String id;

  @Column(name = "application_id")
  public String applicationId;

  @Column(name = "actor_id")
  public long actorId;

  @Column(name = "actor_name")
  public String actorName;

  @Column(name = "action")
  public String action;

  @Column(name = "comment")
  public String comment;

  @Column(name = "created_at")
  public Instant createdAt;
  
}
