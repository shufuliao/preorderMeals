package com.example.preordermeals;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

@EnableScheduling
@SpringBootApplication
public class PreorderMealsApplication {

	public static void main(String[] args) {
		SpringApplication.run(PreorderMealsApplication.class, args);
	}

}
