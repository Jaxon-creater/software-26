package com.campus.m3;

import jakarta.persistence.*;
import java.time.Instant;

@Entity
@Table(name = "repair_tickets")
public class RepairTicket {
  @Id public String id;

  @Column(name = "reporter_id")
  public long reporterId;

  @Column(name = "reporter_name")
  public String reporterName;

  @Column(name = "room_id")
  public long roomId;

  @Column(name = "room_name")
  public String roomName;

  @Column(name = "category")
  public String category;

  @Column(name = "description")
  public String description;

  @Column(name = "status")
  public String status;

  @Column(name = "assigned_to")
  public Long assignedTo;

  @Column(name = "assigned_name")
  public String assignedName;

  @Column(name = "due_at")
  public Instant dueAt;

  @Column(name = "created_at")
  public Instant createdAt;

  @Column(name = "maintenance_at")
  public Instant maintenanceAt;

  @Column(name = "completed_at")
  public Instant completedAt;

  @Column(name = "work_note")
  public String workNote;

  @Column(name = "acceptance_note")
  public String acceptanceNote;

  @Column(name = "rating")
  public Integer rating;

  @Column(name = "escalated")
  public boolean escalated;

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
