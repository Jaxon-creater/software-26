package com.campus.d;

import jakarta.persistence.*;

@Entity
@Table(name = "roles")
public class Role {
  @Id public String id;

  @Column(name = "label")
  public String label;

  @Column(name = "permissions", length = 4000)
  public String permissions;
}
