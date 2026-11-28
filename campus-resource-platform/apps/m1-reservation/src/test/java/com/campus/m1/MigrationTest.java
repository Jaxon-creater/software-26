package com.campus.m1;

import static org.junit.jupiter.api.Assertions.*;

import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;

class MigrationTest {
  @Test
  void upgradesV1WithDataAndRerunIsSafe() {
    String url = "jdbc:h2:mem:migration;MODE=PostgreSQL;DATABASE_TO_LOWER=TRUE;DB_CLOSE_DELAY=-1";
    Flyway.configure()
        .dataSource(url, "sa", "")
        .locations("classpath:db/migration")
        .target("001")
        .load()
        .migrate();
    var jdbc = new JdbcTemplate(new DriverManagerDataSource(url, "sa", ""));
    jdbc.update(
        "insert into"
            + " reservations(id,user_id,user_name,room_id,room_name,seat_id,seat_code,starts_at,ends_at,status,created_at,before_sent,late_sent)"
            + " values('history',1,'学生',1,'教室',1,'S01',CURRENT_TIMESTAMP,CURRENT_TIMESTAMP,'COMPLETED',CURRENT_TIMESTAMP,false,false)");
    var latest =
        Flyway.configure().dataSource(url, "sa", "").locations("classpath:db/migration").load();
    latest.migrate();
    latest.migrate();
    assertEquals(
        1,
        jdbc.queryForObject("select count(*) from reservations where id='history'", Integer.class));
    assertEquals("002", latest.info().current().getVersion().toString());
  }
}
