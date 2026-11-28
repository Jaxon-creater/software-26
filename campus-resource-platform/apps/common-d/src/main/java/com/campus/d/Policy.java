package com.campus.d;

import jakarta.persistence.*;

@Entity
@Table(name = "policies")
public class Policy {
  @Id public Long id;

  @Column(name = "max_hours")
  public int maxHours;

  @Column(name = "approval_hours")
  public int approvalHours;

  @Column(name = "repair_hours")
  public int repairHours;
}
