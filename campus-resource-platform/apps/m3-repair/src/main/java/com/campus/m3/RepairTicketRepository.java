package com.campus.m3;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.*;

public interface RepairTicketRepository extends JpaRepository<RepairTicket, String> {
  @Lock(LockModeType.PESSIMISTIC_WRITE)
  @Query("select x from RepairTicket x where x.id=:id")
  java.util.Optional<RepairTicket> locked(String id);
}
