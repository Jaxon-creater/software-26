package com.campus.m1;

import jakarta.persistence.*;


@Entity
@Table(name = "capacity_lock")
public class CapacityLock {
  @Id public Long id;
}
