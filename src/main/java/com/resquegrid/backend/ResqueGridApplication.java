package com.resquegrid.backend;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableAsync;

/**
 * Main application launcher for ResqueGrid Backend.
 */
@SpringBootApplication
@EnableAsync
public class ResqueGridApplication {

    public static void main(String[] args) {
        SpringApplication.run(ResqueGridApplication.class, args);
    }
}
