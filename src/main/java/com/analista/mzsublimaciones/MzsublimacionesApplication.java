package com.analista.mzsublimaciones;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication
@EnableScheduling
public class MzsublimacionesApplication {

	public static void main(String[] args) {
		SpringApplication.run(MzsublimacionesApplication.class, args);
	}

}
