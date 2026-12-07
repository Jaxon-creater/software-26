package com.campus.m1;

import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
public class ReservationJobs {
  private final ReservationService service;

  public ReservationJobs(ReservationService service) {
    this.service = service;
  }
  

  @Scheduled(
      initialDelayString = "${campus.initial-delay:5000}",
      fixedDelayString = "${campus.job-delay:15000}")
  public void tick() {
    service.tick();
  }
}
