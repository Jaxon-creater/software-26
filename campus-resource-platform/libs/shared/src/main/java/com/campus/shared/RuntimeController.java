package com.campus.shared;

import java.util.*;
import org.springframework.core.env.Environment;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.bind.annotation.*;

@RestController
public class RuntimeController {
  private final JdbcTemplate jdbc;
  private final Environment env;

  public RuntimeController(JdbcTemplate jdbc, Environment env) {
    this.jdbc = jdbc;
    this.env = env;
  }

  @GetMapping("/health")
  public Map<String, Object> health() {
    jdbc.queryForObject("select 1", Integer.class);
    return Map.of("status", "UP", "service", env.getRequiredProperty("campus.name"));
  }

  @GetMapping("/version")
  public Map<String, Object> version() {
    return Map.of(
        "service",
        env.getRequiredProperty("campus.name"),
        "version",
        env.getProperty("BUILD_VERSION", "1.0.0-dev"),
        "commit",
        env.getProperty("BUILD_SHA", "local"));
  }

  @GetMapping("/api/ops/outbox")
  public List<Map<String, Object>> outbox() {
    Auth.require("audit:read");
    return jdbc.queryForList(
        "select id,event_key,target,path,attempts,last_error,available_at,delivered_at from"
            + " outbox_events order by available_at desc fetch first 100 rows only");
  }
}
