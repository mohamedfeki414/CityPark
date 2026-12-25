package com.citypark.spot;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication
@EnableScheduling
public class SpotStatusServiceApplication {

    public static void main(String[] args) {

        SpringApplication.run(
            SpotStatusServiceApplication.class,
            args
        );
    }
}