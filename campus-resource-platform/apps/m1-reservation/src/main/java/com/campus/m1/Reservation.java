package com.campus.m1;

import jakarta.persistence.*;
import java.time.Instant;

@Entity
@Table(name = "reservations")
public class Reservation {
  @Id public String id;

  @Column(name = "user_id")
  public long userId;

  @Column(name = "user_name")
  public String userName;

  @Column(name = "room_id")
  public long roomId;

  @Column(name = "room_name")
  public String roomName;

  @Column(name = "seat_id")
  public long seatId;

  @Column(name = "seat_code")
  public String seatCode;

  @Column(name = "starts_at")
  public Instant startsAt;

  @Column(name = "ends_at")
  public Instant endsAt;

  @Column(name = "status")
  public String status;

  @Column(name = "cancel_reason")
  public String cancelReason;

  @Column(name = "checked_at")
  public Instant checkedAt;

  @Column(name = "created_at")
  public Instant createdAt;

  @Column(name = "before_sent")
  public boolean beforeSent;

  @Column(name = "late_sent")
  public boolean lateSent;
}
