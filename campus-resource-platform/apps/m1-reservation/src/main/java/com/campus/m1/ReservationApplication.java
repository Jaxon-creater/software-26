package com.campus.m1;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication(scanBasePackages = {"com.campus.m1", "com.campus.shared"})
@EnableScheduling
public class ReservationApplication {
  public static void main(String[] args) {
    SpringApplication.run(ReservationApplication.class, args);
  }
}
