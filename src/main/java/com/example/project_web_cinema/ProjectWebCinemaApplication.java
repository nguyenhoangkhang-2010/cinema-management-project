package com.example.project_web_cinema;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

@SpringBootApplication
@org.springframework.scheduling.annotation.EnableScheduling
public class ProjectWebCinemaApplication {

	public static void main(String[] args) {
		SpringApplication.run(ProjectWebCinemaApplication.class, args);
	}

}
