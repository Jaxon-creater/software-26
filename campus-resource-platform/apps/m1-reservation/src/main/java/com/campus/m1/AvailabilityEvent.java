package com.campus.m1;

import jakarta.persistence.*;
import java.time.Instant;

@Entity
@Table(name = "availability_events")
public class AvailabilityEvent {
  @Id public String id;

  @Column(name = "room_id")
  public long roomId;

  @Column(name = "seat_id")
  public Long seatId;

  @Column(name = "source_type")
  public String sourceType;

  @Column(name = "source_id")
  public String sourceId;

  @Column(name = "action")
  public String action;

  @Column(name = "detail")
  public String detail;

  @Column(name = "actor_id")
  public long actorId;

  @Column(name = "created_at")
  public Instant createdAt;
}
