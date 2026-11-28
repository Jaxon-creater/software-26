package com.campus.d;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication(scanBasePackages = {"com.campus.d", "com.campus.shared"})
@EnableScheduling
public class DirectoryApplication {
  public static void main(String[] args) {
    SpringApplication.run(DirectoryApplication.class, args);
  }
}
