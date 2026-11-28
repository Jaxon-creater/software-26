package com.campus.shared;

import org.springframework.boot.*;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

/** Flyway 已在容器启动阶段执行；独立迁移任务退出，不执行演示种子 Runner。 */
@Component
@Order(Integer.MIN_VALUE)
@ConditionalOnProperty(name = "campus.migrate-only", havingValue = "true")
public class MigrationOnly implements CommandLineRunner {
  private final ConfigurableApplicationContext context;

  public MigrationOnly(ConfigurableApplicationContext context) {
    this.context = context;
  }

  public void run(String... args) {
    System.exit(SpringApplication.exit(context, () -> 0));
  }
}
