package com.campus.m2;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.*;

public interface RoomApplicationRepository extends JpaRepository<RoomApplication, String> {
  @Lock(LockModeType.PESSIMISTIC_WRITE)
  @Query("select x from RoomApplication x where x.id=:id")
  java.util.Optional<RoomApplication> locked(String id);
  
}
