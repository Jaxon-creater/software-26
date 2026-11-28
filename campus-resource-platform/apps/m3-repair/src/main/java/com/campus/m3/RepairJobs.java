package com.campus.m3;

import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
public class RepairJobs {
  final RepairService service;

  public RepairJobs(RepairService service) {
    this.service = service;
  }

  @Scheduled(
      initialDelayString = "${campus.initial-delay:5000}",
      fixedDelayString = "${campus.job-delay:5000}")
  public void tick() {
    for (var t : service.tickets().findAll())
      if (!java.util.Set.of("COMPLETED", "CANCELLED").contains(t.status))
        try {
          service.advance(t.id);
        } catch (Exception e) {
          org.slf4j.LoggerFactory.getLogger(getClass()).warn("Repair sync deferred {}", t.id);
        }
  }
}
