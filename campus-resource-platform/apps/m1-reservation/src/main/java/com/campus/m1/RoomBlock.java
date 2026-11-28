package com.campus.m1;

import jakarta.persistence.*;
import java.time.Instant;

@Entity
@Table(name = "room_blocks")
public class RoomBlock {
  @Id public String id;

  @Column(name = "room_id")
  public long roomId;

  @Column(name = "source_type")
  public String sourceType;

  @Column(name = "source_id")
  public String sourceId;

  @Column(name = "source_version")
  public long sourceVersion;

  @Column(name = "starts_at")
  public Instant startsAt;

  @Column(name = "ends_at")
  public Instant endsAt;

  @Column(name = "active")
  public boolean active;
}
