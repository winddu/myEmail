package com.myemail;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication
@EnableScheduling
public class MyEmailApplication {
    public static void main(String[] args) {
        SpringApplication.run(MyEmailApplication.class, args);
    }
}
