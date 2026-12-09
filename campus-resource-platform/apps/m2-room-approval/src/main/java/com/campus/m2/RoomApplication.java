package com.campus.m2;

import jakarta.persistence.*;
import java.time.Instant;

@Entity
@Table(name = "room_applications")
public class RoomApplication {
  @Id public String id;

  @Column(name = "applicant_id")
  public long applicantId;


  @Column(name = "applicant_name")
  public String applicantName;

  @Column(name = "department")
  public String department;

  @Column(name = "room_id")
  public long roomId;

  @Column(name = "room_name")
  public String roomName;

  @Column(name = "starts_at")
  public Instant startsAt;

  @Column(name = "ends_at")
  public Instant endsAt;

  @Column(name = "reason")
  public String reason;

  @Column(name = "participants")
  public int participants;

  @Column(name = "status")
  public String status;

  @Column(name = "expires_at")
  public Instant expiresAt;

  @Column(name = "created_at")
  public Instant createdAt;

  @Column(name = "sync_version")
  public long syncVersion;

  @Column(name = "sync_pending")
  public boolean syncPending;

  @Column(name = "desired_active")
  public boolean desiredActive;

  @Column(name = "target_status")
  public String targetStatus;

  @Column(name = "last_error")
  public String lastError;
  
}
