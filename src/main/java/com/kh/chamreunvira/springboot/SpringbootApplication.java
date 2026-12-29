package com.kh.chamreunvira.springboot;

import java.util.Map;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;

@SpringBootApplication
public class SpringbootApplication {
    public static void main(String[] args) {
        SpringApplication.run(SpringbootApplication.class , args);
    }

    @GetMapping(path = "/health")
    public ResponseEntity<Object> sendHealth() {
        return ResponseEntity.status(200).body("Everything is good.");
    }
}