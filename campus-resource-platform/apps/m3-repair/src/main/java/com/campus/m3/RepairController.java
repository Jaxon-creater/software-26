package com.campus.m3;

import com.campus.shared.*;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.util.*;
import org.springframework.web.bind.annotation.*;

@RestController
public class RepairController {
  final RepairService service;

  public RepairController(RepairService service) {
    this.service = service;
  }

  public record Report(
      @Positive long roomId,
      @NotBlank @Size(max = 80) String category,
      @NotBlank @Size(max = 240) String description) {}

  @PostMapping("/api/m3/tickets")
  public RepairTicket report(@Valid @RequestBody Report req) {
    return service.report(req.roomId(), req.category(), req.description());
  }

  @GetMapping("/api/m3/tickets")
  public List<RepairTicket> list() {
    var u = Auth.user();
    return service.tickets().findAll().stream()
        .filter(t -> service.visible(t, u))
        .sorted(Comparator.comparing((RepairTicket t) -> t.createdAt).reversed())
        .toList();
  }

  public record Assignment(@Positive long technicianId) {}

  @PostMapping("/api/m3/tickets/{id}/assign")
  public RepairTicket assign(@PathVariable String id, @Valid @RequestBody Assignment req) {
    return service.assign(id, req.technicianId());
  }

  @PostMapping("/api/m3/tickets/{id}/start")
  public RepairTicket start(@PathVariable String id) {
    return service.start(id);
  }

  public record Completion(@NotBlank @Size(max = 240) String note) {}

  @PostMapping("/api/m3/tickets/{id}/complete")
  public RepairTicket complete(@PathVariable String id, @Valid @RequestBody Completion req) {
    return service.complete(id, req.note());
  }

  public record Acceptance(
      boolean pass, @Min(0) @Max(5) int rating, @NotBlank @Size(max = 240) String note) {}

  @PostMapping("/api/m3/tickets/{id}/acceptance")
  public RepairTicket acceptance(@PathVariable String id, @Valid @RequestBody Acceptance req) {
    return service.acceptance(id, req.pass(), req.rating(), req.note());
  }

  @PostMapping("/api/m3/tickets/{id}/cancel")
  public RepairTicket cancel(@PathVariable String id) {
    return service.cancel(id);
  }

  @GetMapping("/api/m3/tickets/{id}/events")
  public List<TicketEvent> events(@PathVariable String id) {
    DomainException.check(service.visible(service.find(id), Auth.user()), 403, "无权查看此工单");
    return service.events().findAll().stream()
        .filter(e -> e.ticketId.equals(id))
        .sorted(Comparator.comparing(e -> e.createdAt))
        .toList();
  }
}
