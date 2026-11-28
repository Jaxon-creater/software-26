package com.campus.shared;

import java.time.Clock;
import org.springframework.context.annotation.*;

@Configuration
public class CommonConfig {
  @Bean
  public Clock clock() {
    return Clock.systemUTC();
  }
}
