package com.campus.d;

import jakarta.persistence.*;

@Entity
@Table(name = "users")
public class CampusUser {
  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  public Long id;

  @Column(name = "username")
  public String username;

  @Column(name = "name")
  public String name;

  @Column(name = "department")
  public String department;

  @Column(name = "email")
  public String email;

  @Column(name = "password_hash")
  public String passwordHash;

  @Column(name = "roles")
  public String roles;

  @Column(name = "active")
  public boolean active;

  @Column(name = "token_version")
  public long tokenVersion;
}
