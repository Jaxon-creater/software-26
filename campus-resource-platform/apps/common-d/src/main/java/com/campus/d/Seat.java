package com.campus.d;

import jakarta.persistence.*;

@Entity
@Table(name = "seats")
public class Seat {
  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  public Long id;

  @Column(name = "room_id")
  public long roomId;

  @Column(name = "code")
  public String code;

  @Column(name = "socket")
  public String socket;

  @Column(name = "active")
  public boolean active;
}
