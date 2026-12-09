package com.ericsson.leaving.api;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.integration.config.EnableIntegration;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication
@EnableIntegration
@EnableScheduling
public class LeavingService {
    public static void main(String[] args) {
        SpringApplication.run(LeavingService.class, args);
    }
}
