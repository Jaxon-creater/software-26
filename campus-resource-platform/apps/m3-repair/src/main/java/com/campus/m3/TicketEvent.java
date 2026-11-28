package com.campus.m3;

import jakarta.persistence.*;
import java.time.Instant;

@Entity
@Table(name = "ticket_events")
public class TicketEvent {
  @Id public String id;

  @Column(name = "ticket_id")
  public String ticketId;

  @Column(name = "actor_id")
  public long actorId;

  @Column(name = "action")
  public String action;

  @Column(name = "detail")
  public String detail;

  @Column(name = "created_at")
  public Instant createdAt;
}
