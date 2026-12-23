package com.campus.m2;

import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
public class ApprovalJobs {
  final ApprovalService service;


  public ApprovalJobs(ApprovalService service) {
    this.service = service;
  }

  @Scheduled(
      initialDelayString = "${campus.initial-delay:5000}",
      fixedDelayString = "${campus.job-delay:5000}")
  public void tick() {
    for (var a : service.applications().findAll())
      if (a.syncPending || "PENDING1".equals(a.status) || "PENDING2".equals(a.status))
        try {
          service.advance(a.id);
        } catch (Exception e) {
          org.slf4j.LoggerFactory.getLogger(getClass()).warn("Approval sync deferred {}", a.id);
        }
  }
}
