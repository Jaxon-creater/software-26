package com.campus.d;

import jakarta.persistence.*;

@Entity
@Table(name = "rooms")
public class Room {
  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  public Long id;

  @Column(name = "name")
  public String name;

  @Column(name = "building")
  public String building;

  @Column(name = "department")
  public String department;

  @Column(name = "opens_at")
  public String opensAt;

  @Column(name = "closes_at")
  public String closesAt;

  @Column(name = "active")
  public boolean active;
}
