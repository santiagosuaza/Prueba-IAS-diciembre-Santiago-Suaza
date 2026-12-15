package com.ias.prueba;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

/** Servicio de reembolsos de Pulso Seguros de Salud. @EnableScheduling activa el procesador de pagos (ADR-005). */
@SpringBootApplication
@EnableScheduling
public class PruebaApplication {

	public static void main(String[] args) {
		SpringApplication.run(PruebaApplication.class, args);
	}

}
