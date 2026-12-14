package com.ias.prueba.infrastructure.config;

import java.time.Clock;
import java.time.ZoneId;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/** Beans del producto. El Clock en la zona de negocio permite fijar la fecha en las pruebas (S-07). */
@Configuration
@EnableConfigurationProperties(LibranzaProperties.class)
public class LibranzaConfig {

    @Bean
    public Clock relojNegocio(LibranzaProperties propiedades) {
        return Clock.system(ZoneId.of(propiedades.zonaHoraria()));
    }
}
