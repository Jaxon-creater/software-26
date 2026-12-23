package com.campus.m2;

import com.campus.shared.*;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.time.Instant;
import java.util.*;
import org.springframework.web.bind.annotation.*;

@RestController
public class ApprovalController {
  final ApprovalService service;

  public ApprovalController(ApprovalService service) {
    this.service = service;
  }

  public record Input(
      @Positive long roomId,
      @NotNull Instant startsAt,
      @NotNull Instant endsAt,
      @NotBlank @Size(max = 240) String reason,
      @Min(1) @Max(500) int participants) {}

  @PostMapping("/api/m2/applications")
  public RoomApplication create(@Valid @RequestBody Input input) {
    return service.create(
        input.roomId(), input.startsAt(), input.endsAt(), input.reason(), input.participants());
  }

  @GetMapping("/api/m2/applications")
  public List<RoomApplication> list() {
    var u = Auth.user();
    return service.applications().findAll().stream()
        .filter(a -> service.visible(a, u))
        .sorted(Comparator.comparing((RoomApplication a) -> a.createdAt).reversed())
        .toList();

  }

  public record Decision(boolean approve, @NotBlank @Size(max = 240) String comment) {}

  @PostMapping("/api/m2/applications/{id}/decisions")
  public RoomApplication decision(@PathVariable String id, @Valid @RequestBody Decision decision) {
    return service.decision(id, decision.approve(), decision.comment());
  }

  @PostMapping("/api/m2/applications/{id}/cancel")
  public RoomApplication cancel(@PathVariable String id) {
    return service.cancel(id);
    
  }

  @GetMapping("/api/m2/applications/{id}/actions")
  public List<ApprovalAction> actions(@PathVariable String id) {
    DomainException.check(service.visible(service.find(id), Auth.user()), 403, "无权查看此申请");
    return service.actions().findAll().stream()
        .filter(a -> a.applicationId.equals(id))
        .sorted(Comparator.comparing(a -> a.createdAt))
        .toList();
  }

  @PostMapping("/internal/applications/{id}/impacted")
  public Map<String, Boolean> impacted(
      @PathVariable String id, @RequestBody Map<String, String> body) {
    service.impacted(id, body.getOrDefault("reason", "教室受维修影响"));
    return Map.of("ok", true);
  }
  
  
}
