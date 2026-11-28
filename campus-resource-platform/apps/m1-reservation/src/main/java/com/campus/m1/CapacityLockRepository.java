package com.campus.m1;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.*;

public interface CapacityLockRepository extends JpaRepository<CapacityLock, Long> {
  @Lock(LockModeType.PESSIMISTIC_WRITE)
  @Query("select c from CapacityLock c where c.id=1")
  CapacityLock acquire();
}
