package com.campus.m1;

import org.springframework.data.jpa.repository.JpaRepository;


public interface ReservationRepository extends JpaRepository<Reservation, String> {
  java.util.List<Reservation> findByUserIdOrderByCreatedAtDesc(long userId);
}
