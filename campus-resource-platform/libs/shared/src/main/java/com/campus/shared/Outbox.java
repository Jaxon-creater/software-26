package com.campus.shared;

import com.nimbusds.jose.util.JSONObjectUtils;
import java.sql.Timestamp;
import java.time.Clock;
import java.util.*;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/** 与业务更新共用数据库事务，投递失败会保留并重试；接收方按事件键幂等处理。 */
@Component
public class Outbox {
  private final JdbcTemplate jdbc;
  private final ServiceHttp http;
  private final Clock clock;

  public Outbox(JdbcTemplate jdbc, ServiceHttp http, Clock clock) {
    this.jdbc = jdbc;
    this.http = http;
    this.clock = clock;
  }

  public void enqueue(
      String key, String target, String method, String path, Map<String, Object> body) {
    if (jdbc.queryForObject(
            "select count(*) from outbox_events where event_key=?", Integer.class, key)
        != 0) return;
    jdbc.update(
        "insert into outbox_events(id,event_key,target,method,path,body,attempts,available_at)"
            + " values(?,?,?,?,?,?,0,?)",
        UUID.randomUUID().toString(),
        key,
        target,
        method,
        path,
        JSONObjectUtils.toJSONString(body),
        Timestamp.from(clock.instant()));
  }

  public void notification(String key, long user, String title, String message) {
    enqueue(
        key,
        "d",
        "POST",
        "/internal/notifications",
        Map.of("key", key, "userId", user, "title", title, "message", message));
  }

  public void audit(String key, String action, String object, String detail, long actor) {
    enqueue(
        key,
        "d",
        "POST",
        "/internal/audits",
        Map.of(
            "key", key, "action", action, "objectId", object, "detail", detail, "actorId", actor));
  }

  @Scheduled(
      initialDelayString = "${campus.initial-delay:5000}",
      fixedDelayString = "${campus.outbox-delay:3000}")
  public void dispatch() {
    var items =
        jdbc.queryForList(
            "select * from outbox_events where delivered_at is null and available_at<=? order by"
                + " available_at fetch first 30 rows only",
            Timestamp.from(clock.instant()));
    for (var item : items) {
      String id = (String) item.get("id");
      try {
        http.exchange(
            (String) item.get("target"),
            (String) item.get("method"),
            (String) item.get("path"),
            item.get("body"),
            Map.class);
        jdbc.update(
            "update outbox_events set delivered_at=?,last_error=null where id=?",
            Timestamp.from(clock.instant()),
            id);
      } catch (Exception e) {
        int attempts = ((Number) item.get("attempts")).intValue() + 1;
        jdbc.update(
            "update outbox_events set attempts=?,last_error=?,available_at=? where id=?",
            attempts,
            e.getMessage() == null
                ? "投递失败"
                : e.getMessage().substring(0, Math.min(400, e.getMessage().length())),
            Timestamp.from(clock.instant().plusSeconds(Math.min(300, 5L * attempts))),
            id);
      }
    }
  }
}
